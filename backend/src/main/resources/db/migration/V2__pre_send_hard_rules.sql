create table course_constrained_fact (
    lead_id text not null references lead(id) on delete cascade,
    fact_order integer not null,
    fact_id text not null,
    fact_type text not null,
    fact_value text not null,
    primary key (lead_id, fact_order),
    unique (lead_id, fact_id)
);

create table pre_send_rule_failure (
    message_id text not null references message(id) on delete cascade,
    failure_order integer not null,
    code text not null,
    detail text not null,
    primary key (message_id, failure_order)
);
