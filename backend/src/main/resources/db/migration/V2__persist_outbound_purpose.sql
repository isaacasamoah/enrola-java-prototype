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
    add constraint message_outbound_purpose_matches_direction
    check (
        (
            direction = 'OUTBOUND'
            and outbound_purpose is not null
            and outbound_purpose in (
                'CONTINUE_CONVERSATION',
                'OFFER_BOOKING',
                'COMPLETE_BOOKING'
            )
        )
        or (direction = 'INBOUND' and outbound_purpose is null)
    );
