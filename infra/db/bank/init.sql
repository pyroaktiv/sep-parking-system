\set app_password `cat /run/secrets/db_app_password`
create role bank_app login password :'app_password';
alter schema public owner to bank_app;
