alter table message
    drop constraint message_delivery_authority_is_consistent;

alter table message
    add constraint message_delivery_authority_is_consistent
    check (
        (
            direction = 'OUTBOUND'
            and outbound_purpose in (
                'CONTINUE_CONVERSATION',
                'OFFER_BOOKING',
                'COMPLETE_BOOKING',
                'CLOSE_CONVERSATION'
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
