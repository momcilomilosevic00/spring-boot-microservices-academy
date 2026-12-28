--liquibase formatted sql
--changeset academy:001
CREATE SEQUENCE order_sequence START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE order_item_sequence START WITH 1 INCREMENT BY 50;
CREATE TABLE orders (
    id bigint CONSTRAINT pk_orders PRIMARY KEY,
    status varchar(255) NOT NULL
);
CREATE TABLE order_items (
    id bigint CONSTRAINT pk_order_items PRIMARY KEY,
    order_id bigint NOT NULL,
    product varchar(255) NOT NULL,
    quantity integer NOT NULL,
    CONSTRAINT fk_items_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT chk_items_quantity CHECK (quantity > 0)
);
