\set app_password `cat /run/secrets/db_app_password`
create role parking_app login password :'app_password';
alter schema public owner to parking_app;

create schema audit;
create table audit.audit_log (
    id          bigint generated always as identity primary key,
    occurred_at timestamptz not null,
    actor_type  varchar(20) not null,
    actor_id    varchar(64),
    action      varchar(50) not null,
    entity_type varchar(30),
    entity_id   varchar(64),
    outcome     varchar(10) not null check (outcome in ('SUCCESS', 'FAILURE')),
    source_ip   inet,
    details     jsonb
);
grant usage on schema audit to parking_app;
grant select, insert on audit.audit_log to parking_app;
