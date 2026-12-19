alter table users add column (
    username varchar(16) default null,
    gender varchar(6) default null check (gender in ('FEMALE', 'MALE'))
);
