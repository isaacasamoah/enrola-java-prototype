package com.enrola.conversation.adapter.out.persistence;

import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import com.enrola.conversation.domain.PreSendRuleFailure;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JdbcConversationRepository implements ConversationRepository {

    private final JdbcClient jdbc;

    public JdbcConversationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Conversation save(Conversation conversation) {
        long persistedVersion = conversation.version() == 0
                ? insertAggregate(conversation)
                : updateAggregate(conversation);
        appendMessages(conversation);
        appendEvaluations(conversation);
        conversation.markPersisted(persistedVersion);
        return conversation;
    }

    @Override
    public Optional<Conversation> findById(String conversationId) {
        return findById(conversationId, false);
    }

    @Override
    public Optional<Conversation> findByIdForUpdate(String conversationId) {
        return findById(conversationId, true);
    }

    private Optional<Conversation> findById(String conversationId, boolean forUpdate) {
        String statement = """
                        select c.id as conversation_id,
                               c.version,
                               c.consent_status,
                               c.opted_out_at,
                               c.status as conversation_status,
                               c.quality_status,
                               c.created_at,
                               c.updated_at,
                               l.id as lead_id,
                               l.external_lead_id,
                               l.name,
                               l.course,
                               l.situation,
                               l.study_preference,
                               b.status as booking_status,
                               b.completed_at as booking_completed_at
                          from conversation c
                          join lead l on l.id = c.lead_id
                          join booking_intent b on b.conversation_id = c.id
                         where c.id = :conversationId
                        """ + (forUpdate ? " for update of c" : "");
        Optional<ConversationRow> row = jdbc.sql(statement)
                .param("conversationId", conversationId)
                .query(this::mapConversationRow)
                .optional();
        return row.map(value -> value.restore(
                loadCourseFacts(value.leadId()),
                loadMessages(conversationId),
                loadEvaluations(conversationId)
        ));
    }

    @Override
    public List<PendingEvaluation> findPendingEvaluations() {
        return jdbc.sql("""
                        select c.id as conversation_id,
                               m.id as outbound_message_id
                          from conversation c
                          join message m on m.conversation_id = c.id
                         where c.quality_status = 'PENDING'
                           and m.direction = 'OUTBOUND'
                           and m.delivery_status = 'SENT'
                           and not exists (
                               select 1
                                 from evaluation_snapshot e
                                where e.outbound_message_id = m.id
                           )
                         order by c.created_at, c.id, m.sequence_no
                        """)
                .query((resultSet, rowNumber) -> new PendingEvaluation(
                        resultSet.getString("conversation_id"),
                        resultSet.getString("outbound_message_id")
                ))
                .list();
    }

    private long insertAggregate(Conversation conversation) {
        Lead lead = conversation.lead();
        jdbc.sql("""
                        insert into lead (
                            id, external_lead_id, name, course, situation, study_preference
                        ) values (
                            :id, :externalLeadId, :name, :course, :situation, :studyPreference
                        )
                        """)
                .param("id", lead.id())
                .param("externalLeadId", lead.externalLeadId())
                .param("name", lead.name())
                .param("course", lead.course().name())
                .param("situation", lead.situation())
                .param("studyPreference", lead.studyPreference())
                .update();

        int factOrder = 1;
        for (CourseRecord.ConstrainedFact fact : lead.course().constrainedFacts()) {
            jdbc.sql("""
                            insert into course_constrained_fact (
                                lead_id, fact_order, fact_id, fact_type, fact_value
                            ) values (
                                :leadId, :factOrder, :factId, :factType, :factValue
                            )
                            """)
                    .param("leadId", lead.id())
                    .param("factOrder", factOrder++)
                    .param("factId", fact.id())
                    .param("factType", fact.type().name())
                    .param("factValue", fact.value())
                    .update();
        }

        jdbc.sql("""
                        insert into conversation (
                            id, lead_id, version, consent_status, opted_out_at,
                            status, quality_status, created_at, updated_at
                        ) values (
                            :id, :leadId, 1, :consentStatus, :optedOutAt,
                            :status, :qualityStatus, :createdAt, :updatedAt
                        )
                        """)
                .param("id", conversation.id())
                .param("leadId", lead.id())
                .param("consentStatus", conversation.consentStatus().name())
                .param("optedOutAt", dbTime(conversation.optedOutAt().orElse(null)))
                .param("status", conversation.status().name())
                .param("qualityStatus", conversation.qualityStatus().name())
                .param("createdAt", dbTime(conversation.createdAt()))
                .param("updatedAt", dbTime(conversation.updatedAt()))
                .update();

        jdbc.sql("""
                        insert into booking_intent (conversation_id, status, completed_at)
                        values (:conversationId, :status, :completedAt)
                        """)
                .param("conversationId", conversation.id())
                .param("status", conversation.bookingStatus().name())
                .param("completedAt", dbTime(conversation.bookingCompletedAt().orElse(null)))
                .update();
        return 1;
    }

    private long updateAggregate(Conversation conversation) {
        long newVersion = conversation.version() + 1;
        int updated = jdbc.sql("""
                        update conversation
                           set version = :newVersion,
                               consent_status = :consentStatus,
                               opted_out_at = :optedOutAt,
                               status = :status,
                               quality_status = :qualityStatus,
                               updated_at = :updatedAt
                         where id = :id
                           and version = :expectedVersion
                        """)
                .param("newVersion", newVersion)
                .param("consentStatus", conversation.consentStatus().name())
                .param("optedOutAt", dbTime(conversation.optedOutAt().orElse(null)))
                .param("status", conversation.status().name())
                .param("qualityStatus", conversation.qualityStatus().name())
                .param("updatedAt", dbTime(conversation.updatedAt()))
                .param("id", conversation.id())
                .param("expectedVersion", conversation.version())
                .update();
        if (updated != 1) {
            throw new OptimisticLockingFailureException(
                    "conversation changed before this transition could be persisted"
            );
        }
        jdbc.sql("""
                        update booking_intent
                           set status = :status,
                               completed_at = :completedAt
                         where conversation_id = :conversationId
                        """)
                .param("status", conversation.bookingStatus().name())
                .param("completedAt", dbTime(conversation.bookingCompletedAt().orElse(null)))
                .param("conversationId", conversation.id())
                .update();
        return newVersion;
    }

    private void appendMessages(Conversation conversation) {
        List<Message> messages = conversation.messages();
        for (int index = 0; index < messages.size(); index++) {
            Message message = messages.get(index);
            int inserted = jdbc.sql("""
                            insert into message (
                                id, conversation_id, sequence_no, direction, body,
                                delivery_status, send_mode, provider_receipt, outbound_purpose,
                                design_version, occurred_at
                            ) values (
                                :id, :conversationId, :sequenceNo, :direction, :body,
                                :deliveryStatus, :sendMode, :providerReceipt, :outboundPurpose,
                                :designVersion, :occurredAt
                            )
                            on conflict (id) do nothing
                            """)
                    .param("id", message.id())
                    .param("conversationId", conversation.id())
                    .param("sequenceNo", index + 1)
                    .param("direction", message.direction().name())
                    .param("body", message.body())
                    .param("deliveryStatus", message.deliveryStatus().name())
                    .param("sendMode", message.sendMode() == null ? null : message.sendMode().name())
                    .param("providerReceipt", message.providerReceipt())
                    .param("outboundPurpose", message.outboundPurpose() == null
                            ? null
                            : message.outboundPurpose().name())
                    .param("designVersion", message.designVersion())
                    .param("occurredAt", dbTime(message.occurredAt()))
                    .update();
            if (inserted == 0) {
                continue;
            }
            int failureOrder = 1;
            for (PreSendRuleFailure failure : message.refusalReasons()) {
                jdbc.sql("""
                                insert into pre_send_rule_failure (
                                    message_id, failure_order, code, detail
                                ) values (
                                    :messageId, :failureOrder, :code, :detail
                                )
                                """)
                        .param("messageId", message.id())
                        .param("failureOrder", failureOrder++)
                        .param("code", failure.code().name())
                        .param("detail", failure.detail())
                        .update();
            }
        }
    }

    private void appendEvaluations(Conversation conversation) {
        List<EvaluationSnapshot> evaluations = conversation.evaluations();
        for (int index = 0; index < evaluations.size(); index++) {
            EvaluationSnapshot evaluation = evaluations.get(index);
            JudgeAssessment judge = evaluation.judge().orElse(null);
            int inserted = jdbc.sql("""
                            insert into evaluation_snapshot (
                                id, conversation_id, outbound_message_id, sequence_no,
                                source, evaluator_version, judge_status,
                                score, summary, explanation, assessed_at
                            ) values (
                                :id, :conversationId, :outboundMessageId, :sequenceNo,
                                :source, :evaluatorVersion, :judgeStatus,
                                :score, :summary, :explanation, :assessedAt
                            )
                            on conflict (id) do nothing
                            """)
                    .param("id", evaluation.id())
                    .param("conversationId", conversation.id())
                    .param("outboundMessageId", evaluation.outboundMessageId())
                    .param("sequenceNo", index + 1)
                    .param("source", evaluation.source())
                    .param("evaluatorVersion", evaluation.evaluatorVersion())
                    .param("judgeStatus", judge == null ? "UNAVAILABLE" : "AVAILABLE")
                    .param("score", judge == null ? null : judge.score())
                    .param("summary", judge == null ? null : judge.summary())
                    .param("explanation", judge == null ? null : judge.explanation())
                    .param("assessedAt", dbTime(evaluation.assessedAt()))
                    .update();
            if (inserted == 0) {
                continue;
            }
            int guardrailOrder = 1;
            for (GuardrailCheckResult guardrail : evaluation.guardrails()) {
                jdbc.sql("""
                                insert into evaluation_guardrail (
                                    evaluation_id, guardrail_order, code, status, detail
                                ) values (
                                    :evaluationId, :guardrailOrder, :code, :status, :detail
                                )
                                """)
                        .param("evaluationId", evaluation.id())
                        .param("guardrailOrder", guardrailOrder++)
                        .param("code", guardrail.code())
                        .param("status", guardrail.status().name())
                        .param("detail", guardrail.detail())
                        .update();
            }
            if (judge == null) {
                continue;
            }
            int signalOrder = 1;
            for (Map.Entry<String, Integer> signal : judge.signals().entrySet()) {
                jdbc.sql("""
                                insert into evaluation_signal (
                                    evaluation_id, signal_order, name, score
                                ) values (
                                    :evaluationId, :signalOrder, :name, :score
                                )
                                """)
                        .param("evaluationId", evaluation.id())
                        .param("signalOrder", signalOrder++)
                        .param("name", signal.getKey())
                        .param("score", signal.getValue())
                        .update();
            }
        }
    }

    private List<Message> loadMessages(String conversationId) {
        return jdbc.sql("""
                        select id, direction, body, delivery_status, send_mode,
                               provider_receipt, outbound_purpose, design_version, occurred_at
                          from message
                         where conversation_id = :conversationId
                         order by sequence_no
                        """)
                .param("conversationId", conversationId)
                .query((resultSet, rowNumber) -> new Message(
                        resultSet.getString("id"),
                        Message.Direction.valueOf(resultSet.getString("direction")),
                        resultSet.getString("body"),
                        Message.DeliveryStatus.valueOf(resultSet.getString("delivery_status")),
                        nullableSendMode(resultSet.getString("send_mode")),
                        resultSet.getString("provider_receipt"),
                        nullableOutboundPurpose(resultSet.getString("outbound_purpose")),
                        resultSet.getString("design_version"),
                        loadPreSendRuleFailures(resultSet.getString("id")),
                        readInstant(resultSet, "occurred_at")
                ))
                .list();
    }

    private List<PreSendRuleFailure> loadPreSendRuleFailures(String messageId) {
        return jdbc.sql("""
                        select code, detail
                          from pre_send_rule_failure
                         where message_id = :messageId
                         order by failure_order
                        """)
                .param("messageId", messageId)
                .query((resultSet, rowNumber) -> new PreSendRuleFailure(
                        PreSendRuleFailure.Code.valueOf(resultSet.getString("code")),
                        resultSet.getString("detail")
                ))
                .list();
    }

    private List<CourseRecord.ConstrainedFact> loadCourseFacts(String leadId) {
        return jdbc.sql("""
                        select fact_id, fact_type, fact_value
                          from course_constrained_fact
                         where lead_id = :leadId
                         order by fact_order
                        """)
                .param("leadId", leadId)
                .query((resultSet, rowNumber) -> new CourseRecord.ConstrainedFact(
                        resultSet.getString("fact_id"),
                        CourseRecord.Type.valueOf(resultSet.getString("fact_type")),
                        resultSet.getString("fact_value")
                ))
                .list();
    }

    private List<EvaluationSnapshot> loadEvaluations(String conversationId) {
        return jdbc.sql("""
                        select id, outbound_message_id, source, evaluator_version, judge_status,
                               score, summary, explanation, assessed_at
                          from evaluation_snapshot
                         where conversation_id = :conversationId
                         order by sequence_no
                        """)
                .param("conversationId", conversationId)
                .query((resultSet, rowNumber) -> new EvaluationSnapshot(
                        resultSet.getString("id"),
                        resultSet.getString("outbound_message_id"),
                        resultSet.getString("source"),
                        resultSet.getString("evaluator_version"),
                        loadGuardrails(resultSet.getString("id")),
                        loadJudge(resultSet),
                        readInstant(resultSet, "assessed_at")
                ))
                .list();
    }

    private Optional<JudgeAssessment> loadJudge(ResultSet resultSet) throws SQLException {
        String status = resultSet.getString("judge_status");
        if ("UNAVAILABLE".equals(status)) {
            if (resultSet.getObject("score") != null
                    || resultSet.getString("summary") != null
                    || resultSet.getString("explanation") != null
                    || !loadSignals(resultSet.getString("id")).isEmpty()) {
                throw new IllegalStateException("unavailable judge row contains judge data");
            }
            return Optional.empty();
        }
        if (!"AVAILABLE".equals(status)) {
            throw new IllegalStateException("evaluation has an unknown judge status");
        }
        Integer score = resultSet.getObject("score", Integer.class);
        if (score == null) {
            throw new IllegalStateException("available judge row has no score");
        }
        return Optional.of(new JudgeAssessment(
                score,
                resultSet.getString("summary"),
                resultSet.getString("explanation"),
                loadSignals(resultSet.getString("id"))
        ));
    }

    private List<GuardrailCheckResult> loadGuardrails(String evaluationId) {
        return jdbc.sql("""
                        select code, status, detail
                          from evaluation_guardrail
                         where evaluation_id = :evaluationId
                         order by guardrail_order
                        """)
                .param("evaluationId", evaluationId)
                .query((resultSet, rowNumber) -> new GuardrailCheckResult(
                        resultSet.getString("code"),
                        GuardrailCheckResult.Status.valueOf(resultSet.getString("status")),
                        resultSet.getString("detail")
                ))
                .list();
    }

    private Map<String, Integer> loadSignals(String evaluationId) {
        Map<String, Integer> signals = new LinkedHashMap<>();
        jdbc.sql("""
                        select name, score
                          from evaluation_signal
                         where evaluation_id = :evaluationId
                         order by signal_order
                        """)
                .param("evaluationId", evaluationId)
                .query((resultSet, rowNumber) -> Map.entry(
                        resultSet.getString("name"),
                        resultSet.getInt("score")
                ))
                .list()
                .forEach(entry -> signals.put(entry.getKey(), entry.getValue()));
        return signals;
    }

    private ConversationRow mapConversationRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new ConversationRow(
                resultSet.getString("conversation_id"),
                resultSet.getLong("version"),
                Conversation.ConsentStatus.valueOf(resultSet.getString("consent_status")),
                readInstant(resultSet, "opted_out_at"),
                Conversation.ConversationStatus.valueOf(resultSet.getString("conversation_status")),
                Conversation.QualityStatus.valueOf(resultSet.getString("quality_status")),
                readInstant(resultSet, "created_at"),
                readInstant(resultSet, "updated_at"),
                resultSet.getString("lead_id"),
                resultSet.getString("external_lead_id"),
                resultSet.getString("name"),
                resultSet.getString("course"),
                resultSet.getString("situation"),
                resultSet.getString("study_preference"),
                Conversation.BookingStatus.valueOf(resultSet.getString("booking_status")),
                readInstant(resultSet, "booking_completed_at")
        );
    }

    private static OffsetDateTime dbTime(Instant value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }

    private static Instant readInstant(ResultSet resultSet, String column) throws SQLException {
        OffsetDateTime value = resultSet.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static Message.SendMode nullableSendMode(String value) {
        return value == null ? null : Message.SendMode.valueOf(value);
    }

    private static Conversation.OutboundPurpose nullableOutboundPurpose(String value) {
        return value == null ? null : Conversation.OutboundPurpose.valueOf(value);
    }

    private record ConversationRow(
            String id,
            long version,
            Conversation.ConsentStatus consentStatus,
            Instant optedOutAt,
            Conversation.ConversationStatus status,
            Conversation.QualityStatus qualityStatus,
            Instant createdAt,
            Instant updatedAt,
            String leadId,
            String externalLeadId,
            String leadName,
            String courseName,
            String situation,
            String studyPreference,
            Conversation.BookingStatus bookingStatus,
            Instant bookingCompletedAt
    ) {
        Conversation restore(
                List<CourseRecord.ConstrainedFact> courseFacts,
                List<Message> messages,
                List<EvaluationSnapshot> evaluations
        ) {
            return Conversation.restore(
                    id,
                    new Lead(
                            leadId,
                            externalLeadId,
                            leadName,
                            new CourseRecord(courseName, courseFacts),
                            situation,
                            studyPreference
                    ),
                    version,
                    consentStatus,
                    optedOutAt,
                    status,
                    bookingStatus,
                    bookingCompletedAt,
                    qualityStatus,
                    createdAt,
                    updatedAt,
                    messages,
                    evaluations
            );
        }
    }
}
