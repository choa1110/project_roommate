alter table house add column hidden boolean not null default false;
create table video_cleanup (
 asset varchar(80) primary key,
 due timestamp with time zone not null,
 attempts integer not null default 0
);
