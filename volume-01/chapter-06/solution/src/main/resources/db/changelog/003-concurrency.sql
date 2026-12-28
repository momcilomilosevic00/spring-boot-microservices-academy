--liquibase formatted sql
--changeset academy:003
ALTER TABLE orders ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN aggregate_change bigint NOT NULL DEFAULT 0;
ALTER TABLE order_items ADD CONSTRAINT uq_items_order_product
    UNIQUE (order_id, product);
