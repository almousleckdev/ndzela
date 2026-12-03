-- V78__mali_skyers.sql: corrects the placeholder Angata data (V24/V25) with SKYERS's real registered details.
UPDATE countries SET legal_name = 'SKYERS', legal_form = NULL, contract_prefix = 'SKY-', contract_template = NULL,
    head_office = 'Hamdallaye ACI 2000, Rue 229, Porte 336, BP E2784, Bamako, Mali',
    legal_phone = '+223 20 22 01 91/99', legal_email = NULL, registry_number = NULL, signing_city = 'Bamako'
WHERE code = 'ML';

INSERT INTO payment_operators (id, country_id, code, label, sort_order, active)
SELECT gen_random_uuid(), id, 'WAVE', 'Wave', 3, FALSE FROM countries WHERE code = 'ML'
ON CONFLICT (country_id, code) DO NOTHING;
