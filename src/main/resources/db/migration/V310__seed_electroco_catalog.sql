-- Seed the local ElectroCo mock service so the Compose payment path is configured on a clean clone.
INSERT INTO billers (id, code, name, protocol, is_active)
VALUES ('3f4f3af2-63b5-4ad4-9bb0-000000000001', 'ELECTROCO', 'ElectroCo', 'REST_JSON', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active)
SELECT '3f4f3af2-63b5-4ad4-9bb0-000000000002', b.id, 'Electricity bill', 'ELECTRICITY', 5.00, 10000.00, TRUE
FROM billers b
WHERE b.code = 'ELECTROCO'
  AND NOT EXISTS (SELECT 1 FROM services s WHERE s.biller_id = b.id AND s.name = 'Electricity bill');

INSERT INTO biller_input_fields (service_id, field_name, label, field_type, is_required)
SELECT s.id, 'meterNumber', 'Meter number', 'TEXT', TRUE
FROM services s
JOIN billers b ON b.id = s.biller_id
WHERE b.code = 'ELECTROCO'
  AND s.name = 'Electricity bill'
  AND NOT EXISTS (
      SELECT 1 FROM biller_input_fields f
      WHERE f.service_id = s.id AND f.field_name = 'meterNumber'
  );
