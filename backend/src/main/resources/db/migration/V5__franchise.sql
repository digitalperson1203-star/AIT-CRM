create table prospects (
 id varchar(36) primary key, rev integer not null, phone varchar(15) unique not null,
 owner varchar(64) references staff(login) not null, payload text not null);
create index prospects_owner on prospects(owner,id);
create table collateral(id varchar(36) primary key, title varchar(100) not null,
 kind varchar(32) not null, content bytea not null, added timestamp with time zone default current_timestamp);
create table leaflet_links(token varchar(36) primary key, asset varchar(36) references collateral(id) on delete cascade, expires timestamp with time zone not null);
create table prospect_shares(token varchar(36) primary key references leaflet_links(token) on delete cascade, prospect varchar(36) references prospects(id));
