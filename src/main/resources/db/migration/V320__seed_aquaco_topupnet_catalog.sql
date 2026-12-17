-- Seed the two additional required biller mocks for the local Docker demo.
INSERT INTO billers (id, code, name, protocol, is_active)
VALUES ('3f4f3af2-63b5-4ad4-9bb0-000000000011', 'AQUACO', 'AquaCo', 'SOAP_XML', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active)
SELECT '3f4f3af2-63b5-4ad4-9bb0-000000000012', b.id, 'Water bill', 'WATER', 5.00, 10000.00, TRUE
FROM billers b
WHERE b.code = 'AQUACO'
  AND NOT EXISTS (SELECT 1 FROM services s WHERE s.biller_id = b.id AND s.name = 'Water bill');

INSERT INTO biller_input_fields (service_id, field_name, label, field_type, is_required)
SELECT s.id, 'accountNo', 'Account number', 'TEXT', TRUE
FROM services s JOIN billers b ON b.id = s.biller_id
WHERE b.code = 'AQUACO' AND s.name = 'Water bill'
  AND NOT EXISTS (SELECT 1 FROM biller_input_fields f WHERE f.service_id = s.id AND f.field_name = 'accountNo');

INSERT INTO billers (id, code, name, protocol, is_active)
VALUES ('3f4f3af2-63b5-4ad4-9bb0-000000000021', 'TOPUPNET', 'TopUpNet', 'ASYNC_CALLBACK', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO services (id, biller_id, name, service_type, min_amount, max_amount, is_active)
SELECT '3f4f3af2-63b5-4ad4-9bb0-000000000022', b.id, 'Mobile top-up', 'MOBILE_TOPUP', 1.00, 10000.00, TRUE
FROM billers b
WHERE b.code = 'TOPUPNET'
  AND NOT EXISTS (SELECT 1 FROM services s WHERE s.biller_id = b.id AND s.name = 'Mobile top-up');

INSERT INTO biller_input_fields (service_id, field_name, label, field_type, is_required)
SELECT s.id, 'mobileNumber', 'Mobile number', 'TEXT', TRUE
FROM services s JOIN billers b ON b.id = s.biller_id
WHERE b.code = 'TOPUPNET' AND s.name = 'Mobile top-up'
  AND NOT EXISTS (SELECT 1 FROM biller_input_fields f WHERE f.service_id = s.id AND f.field_name = 'mobileNumber');

INSERT INTO biller_input_fields (service_id, field_name, label, field_type, is_required)
SELECT s.id, 'amount', 'Top-up amount', 'DECIMAL', FALSE
FROM services s JOIN billers b ON b.id = s.biller_id
WHERE b.code = 'TOPUPNET' AND s.name = 'Mobile top-up'
  AND NOT EXISTS (SELECT 1 FROM biller_input_fields f WHERE f.service_id = s.id AND f.field_name = 'amount');
