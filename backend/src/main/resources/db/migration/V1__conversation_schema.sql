create table lead (
    id text primary key,
    external_lead_id text not null unique,
    name text not null,
    course text not null,
    situation text not null,
    study_preference text not null
);

create table conversation (
    id text primary key,
    lead_id text not null unique references lead(id),
    version bigint not null,
    consent_status text not null,
    opted_out_at timestamptz,
    status text not null,
    quality_status text not null,
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create table booking_intent (
    conversation_id text primary key references conversation(id) on delete cascade,
    status text not null,
    completed_at timestamptz
);

create table message (
    id text primary key,
    conversation_id text not null references conversation(id) on delete cascade,
    sequence_no integer not null,
    direction text not null,
    body text not null,
    delivery_status text not null,
    send_mode text,
    provider_receipt text,
    occurred_at timestamptz not null,
    unique (conversation_id, sequence_no)
);

create table evaluation_snapshot (
    id text primary key,
    conversation_id text not null references conversation(id) on delete cascade,
    outbound_message_id text not null references message(id),
    sequence_no integer not null,
    source text not null,
    evaluator_version text not null,
    score integer not null check (score between 0 and 100),
    summary text not null,
    explanation text not null,
    assessed_at timestamptz not null,
    unique (conversation_id, sequence_no)
);

create table evaluation_signal (
    evaluation_id text not null references evaluation_snapshot(id) on delete cascade,
    signal_order integer not null,
    name text not null,
    score integer not null check (score between 0 and 100),
    primary key (evaluation_id, signal_order),
    unique (evaluation_id, name)
);
