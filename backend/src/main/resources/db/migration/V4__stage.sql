alter table deals add column stage integer check(stage between 0 and 8);
create index by_stage on deals(stage,id);
create index by_seller on deals(owner,id);
