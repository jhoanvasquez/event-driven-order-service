-- Orders and their lines. The schema is owned by Flyway; Hibernate validates against it.

create table orders (
    id              uuid         primary key,
    status          varchar(32)  not null,
    correlation_id  uuid         not null,
    idempotency_key varchar(200) not null,
    version         bigint       not null,
    constraint uq_orders_idempotency_key unique (idempotency_key)
);

create table order_lines (
    order_id            uuid          not null,
    sku                 varchar(100)  not null,
    quantity            integer       not null,
    unit_price_amount   numeric(19,4) not null,
    unit_price_currency varchar(3)    not null,
    constraint fk_order_lines_order foreign key (order_id) references orders (id)
);

create index idx_order_lines_order_id on order_lines (order_id);
