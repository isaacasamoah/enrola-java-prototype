package com.enrola.conversation;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class CompositeEvaluationMigrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Test
    void v4MigratesExistingFixtureMetadataWithoutRescoringHistory() throws Exception {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .target("3")
                .load()
                .migrate();
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword()
        ); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    insert into lead (
                        id, external_lead_id, name, course, situation, study_preference
                    ) values (
                        'lead-1', 'crm-1', 'Maya Chen', 'Diploma of Community Services',
                        'Career changer working full time', 'Prefers evenings'
                    )
                    """);
            statement.executeUpdate("""
                    insert into conversation (
                        id, lead_id, version, consent_status, status, quality_status,
                        created_at, updated_at
                    ) values (
                        'conversation-1', 'lead-1', 1, 'ACTIVE', 'AWAITING_REPLY', 'AVAILABLE',
                        '2026-07-30T00:00:00Z', '2026-07-30T00:00:01Z'
                    )
                    """);
            statement.executeUpdate("""
                    insert into booking_intent (conversation_id, status)
                    values ('conversation-1', 'NOT_OFFERED')
                    """);
            statement.executeUpdate("""
                    insert into message (
                        id, conversation_id, sequence_no, direction, body, delivery_status,
                        send_mode, provider_receipt, outbound_purpose, occurred_at
                    ) values (
                        'message-1', 'conversation-1', 1, 'OUTBOUND',
                        'Hello Maya. Reply STOP to opt out.', 'SENT',
                        'AUTOMATIC', 'receipt-1', 'CONTINUE_CONVERSATION',
                        '2026-07-30T00:00:01Z'
                    )
                    """);
            statement.executeUpdate("""
                    insert into evaluation_snapshot (
                        id, conversation_id, outbound_message_id, sequence_no,
                        source, evaluator_version, score, summary, explanation, assessed_at
                    ) values (
                        'evaluation-1', 'conversation-1', 'message-1', 1,
                        'independent-evaluator', 'local-demo-evaluator-v1', 84,
                        'Fixture summary', 'Fixture explanation', '2026-07-30T00:00:02Z'
                    )
                    """);
            String[] names = {
                    "Context use",
                    "Relevance",
                    "Empathy & tone",
                    "Grounding",
                    "Clarity",
                    "Next step"
            };
            for (int index = 0; index < names.length; index++) {
                statement.executeUpdate("""
                        insert into evaluation_signal (
                            evaluation_id, signal_order, name, score
                        ) values (
                            'evaluation-1', %d, '%s', %d
                        )
                        """.formatted(index + 1, names[index], 80 + index));
            }
        }

        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword()
        ); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     select source, evaluator_version, judge_status, score,
                            (select count(*) from evaluation_signal
                              where evaluation_id = evaluation_snapshot.id) as signal_count,
                            (select count(*) from evaluation_guardrail
                              where evaluation_id = evaluation_snapshot.id) as guardrail_count,
                            (select column_default
                               from information_schema.columns
                              where table_schema = 'public'
                                and table_name = 'evaluation_snapshot'
                                and column_name = 'judge_status') as judge_status_default
                       from evaluation_snapshot
                      where id = 'evaluation-1'
                     """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("source")).isEqualTo("fixture-evaluator");
            assertThat(result.getString("evaluator_version")).isEqualTo("fixture-evaluator-v1");
            assertThat(result.getString("judge_status")).isEqualTo("AVAILABLE");
            assertThat(result.getInt("score")).isEqualTo(84);
            assertThat(result.getInt("signal_count")).isEqualTo(6);
            assertThat(result.getInt("guardrail_count")).isZero();
            assertThat(result.getString("judge_status_default")).isNull();
            assertThat(result.next()).isFalse();
        }
    }
}
