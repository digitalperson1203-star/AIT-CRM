create table handoff(deal_id varchar(36) primary key, actor varchar(64) not null, started timestamp with time zone default current_timestamp);
alter table staff add column generation int not null default 0;
