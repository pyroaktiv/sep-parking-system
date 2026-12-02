create unique index if not exists parking_order_one_pending
    on parking_order (vehicle_id, zone_id) where status = 'PENDING';

create unique index if not exists vehicle_plate_active
    on vehicle (owner_id, plate_normalized) where deleted_at is null;

insert into zone (id, code, name, type, address, color, currency,
                  regular_unit_minutes, regular_unit_price, max_regular_units,
                  extended_unit_minutes, extended_unit_price, max_extended_units,
                  billing_start, billing_end, active, created_at, updated_at)
values
    ('00000000-0000-0000-0000-00000000000a', 'ZONA_A',       'Zona A',       'ZONE',     null,                   '#8E44AD', 'RSD', 60, 12000, 1, 30,  9000, 0, '07:00', '21:00', true, now(), now()),
    ('00000000-0000-0000-0000-000000000001', 'ZONA_I',       'Zona I',       'ZONE',     null,                   '#E53935', 'RSD', 60,  7000, 2, 30,  5000, 1, '07:00', '21:00', true, now(), now()),
    ('00000000-0000-0000-0000-000000000002', 'ZONA_II',      'Zona II',      'ZONE',     null,                   '#F5C400', 'RSD', 60,  4800, 2, 30,  6000, 2, '07:00', '21:00', true, now(), now()),
    ('00000000-0000-0000-0000-000000000003', 'ZONA_III',     'Zona III',     'ZONE',     null,                   '#2E9D4A', 'RSD', 30,  1800, 6, 30,  2500, 2, '07:00', '21:00', true, now(), now()),
    ('00000000-0000-0000-0000-000000000004', 'GARAZA_SPENS', 'Garaža Spens', 'LOCATION', 'Sutjeska 2, Novi Sad', '#1E88E5', 'RSD', 60,  8000, 8, 60, 10000, 4, '00:00', '23:59', true, now(), now())
on conflict (id) do nothing;
