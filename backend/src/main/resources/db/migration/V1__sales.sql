create table staff(login varchar(64) primary key, display_name varchar(90) not null, job varchar(24) not null, secret varchar(150) not null, enabled boolean not null default true);
create table deals(id varchar(36) primary key, rev int not null, owner varchar(64) references staff(login), identity_key varchar(240) not null unique, payload text not null);
create index by_owner on deals(owner);
create table targets(login varchar(64) references staff(login), period varchar(7), amount bigint not null, primary key(login,period));
create table audit(id bigint generated always as identity primary key, actor varchar(64), event varchar(250), happened timestamp with time zone default current_timestamp);
