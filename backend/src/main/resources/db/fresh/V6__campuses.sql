alter table member add column campus_verified_until timestamp with time zone;
alter table member add column campus_domain varchar(255);
create table campus_school (school varchar(100) primary key);
create table campus_domain (
 domain varchar(253) primary key, school varchar(100) not null references campus_school(school),
 evidence varchar(2048) not null, enabled boolean not null
);
create table campus_suggestion (member_id bigint primary key references member(id) on delete cascade,
 school varchar(100) not null);
