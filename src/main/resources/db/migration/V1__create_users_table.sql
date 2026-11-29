create table users
(
    id         bigint primary key auto_increment,
    phone_number   varchar(32) not null unique,
    created_at datetime(6) not null default current_timestamp(6)
);
