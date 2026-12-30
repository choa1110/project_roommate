create table campus_review (
 school varchar(100) primary key references campus_school(school),
 finding varchar(32) not null,
 evidence varchar(2048),
 shared_school varchar(100) references campus_school(school),
 reviewed_on date not null
);
