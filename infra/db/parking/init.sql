\set app_password `cat /run/secrets/db_app_password`
create role parking_app login password :'app_password';
alter schema public owner to parking_app;
