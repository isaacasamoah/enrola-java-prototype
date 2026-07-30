create table course_constrained_fact (
    lead_id text not null references lead(id) on delete cascade,
    fact_order integer not null,
    fact_id text not null,
    fact_type text not null,
    fact_value text not null,
    primary key (lead_id, fact_order),
    unique (lead_id, fact_id)
);

alter table message add column outbound_purpose text;

update message
   set outbound_purpose = case
       when sequence_no in (1, 3) then 'CONTINUE_CONVERSATION'
       when sequence_no = 5 then 'OFFER_BOOKING'
   end
 where direction = 'OUTBOUND';

do $$
begin
    if exists (
        select 1
          from message
         where direction = 'OUTBOUND'
           and outbound_purpose is null
    ) then
        raise exception 'cannot infer purpose for an existing outbound message';
    end if;

    if exists (
        select 1
          from conversation
         where status = 'BOOKING_COMPLETE'
    ) then
        raise exception 'legacy silent booking completions require explicit reset before migration';
    end if;
end
$$;

alter table message
    add constraint message_delivery_authority_is_consistent
    check (
        (
            direction = 'OUTBOUND'
            and outbound_purpose in (
                'CONTINUE_CONVERSATION',
                'OFFER_BOOKING',
                'COMPLETE_BOOKING'
            )
            and (
                (
                    delivery_status = 'SENT'
                    and send_mode = 'AUTOMATIC'
                    and provider_receipt is not null
                )
                or (
                    delivery_status = 'REFUSED'
                    and send_mode is null
                    and provider_receipt is null
                )
            )
        )
        or (
            direction = 'INBOUND'
            and delivery_status = 'RECEIVED'
            and send_mode is null
            and provider_receipt is null
            and outbound_purpose is null
        )
    );

create table pre_send_rule_failure (
    message_id text not null references message(id) on delete cascade,
    failure_order integer not null,
    code text not null,
    detail text not null,
    primary key (message_id, failure_order)
);
