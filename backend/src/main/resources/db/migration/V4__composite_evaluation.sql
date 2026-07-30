alter table evaluation_snapshot
    add column judge_status text not null default 'AVAILABLE';

update evaluation_snapshot
   set source = 'fixture-evaluator',
       evaluator_version = 'fixture-evaluator-v1'
 where evaluator_version = 'local-demo-evaluator-v1';

alter table evaluation_snapshot
    alter column score drop not null,
    alter column summary drop not null,
    alter column explanation drop not null;

alter table evaluation_snapshot
    add constraint evaluation_judge_is_coherent
    check (
        (
            judge_status = 'AVAILABLE'
            and score is not null
            and summary is not null
            and explanation is not null
        )
        or (
            judge_status = 'UNAVAILABLE'
            and score is null
            and summary is null
            and explanation is null
        )
    );

alter table evaluation_snapshot
    alter column judge_status drop default;

create table evaluation_guardrail (
    evaluation_id text not null references evaluation_snapshot(id) on delete cascade,
    guardrail_order integer not null,
    code text not null,
    status text not null check (status in ('PASS', 'WARNING', 'FAIL', 'NOT_APPLICABLE')),
    detail text not null,
    primary key (evaluation_id, guardrail_order),
    unique (evaluation_id, code)
);
