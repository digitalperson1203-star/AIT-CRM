create table submissions (
 deal_id varchar(36) not null, rev integer not null, channel varchar(16) not null,
 actor varchar(64) not null, started timestamp with time zone default current_timestamp,
 provider_id varchar(300), primary key(deal_id,rev,channel)
);
