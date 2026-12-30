create table campus_school (school varchar(100) primary key);
create table campus_domain (
 domain varchar(253) primary key, school varchar(100) not null references campus_school(school),
 evidence varchar(2048) not null, enabled boolean not null
);
create table campus_suggestion (member_id bigint primary key references member(id) on delete cascade,
 school varchar(100) not null);

create table campus_review (
 school varchar(100) primary key references campus_school(school),
 finding varchar(32) not null,
 evidence varchar(2048),
 shared_school varchar(100) references campus_school(school),
 reviewed_on date not null
);
create table video_cleanup (
 asset varchar(80) primary key,
 due timestamp with time zone not null,
 attempts integer not null default 0
);
