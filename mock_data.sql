BEGIN;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM users WHERE role = 'SUPER_ADMIN') THEN
        RAISE EXCEPTION 'No super admin yet: start the backend once so it creates one, then run this file.';
    END IF;
    IF EXISTS (SELECT 1 FROM tasks) OR EXISTS (SELECT 1 FROM mlvt_returnees) OR EXISTS (SELECT 1 FROM idpoor_households) THEN
        RAISE EXCEPTION 'This database already has case data. Reset it, start the backend once, then run this file.';
    END IF;
END $$;

CREATE TEMPORARY TABLE mock_admin ON COMMIT DROP AS
SELECT id FROM users WHERE role = 'SUPER_ADMIN' ORDER BY id LIMIT 1;

INSERT INTO users (username, password_hash, has_temporary_password, full_name, email, role, is_active, created_by_id, created_at)
SELECT v.username, '$2a$10$R9gC9s0uxbdrLLqM.Oz5f.8gKxE9IwoiGNXmqPaMtYA5OY/5ScDhe', v.temporary_password, v.full_name, v.email, v.role, v.active, mock_admin.id, v.created_at
FROM (VALUES
    ('admin.demo', 'Demo Admin', 'admin.demo@example.com', 'ADMIN', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010201.a', 'Demo Officer Banteay Neang A', 'officer.010201.a@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010201.b', 'Demo Officer Banteay Neang B', 'officer.010201.b@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010202', 'Demo Officer Bat Trang', 'officer.010202@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020101', 'Demo Officer Kantueu Muoy', 'officer.020101@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020102', 'Demo Officer Kantueu Pir', 'officer.020102@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.170101', 'Demo Officer Char Chhuk', 'officer.170101@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.170102', 'Demo Officer Doun Paeng', 'officer.170102@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.220101', 'Demo Officer Anlung Veaeng', 'officer.220101@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.220103', 'Demo Officer Trapeang Tav', 'officer.220103@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.240101', 'Demo Officer Pailin', 'officer.240101@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.240102', 'Demo Officer Ou Ta Vau', 'officer.240102@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010202.old', 'Former Officer Bat Trang', 'officer.010202.old@example.com', 'OFFICER', false, false, TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020101.new', 'New Officer Kantueu Muoy', 'officer.020101.new@example.com', 'OFFICER', true, true, TIMESTAMPTZ '2026-11-21T22:09+07:00')
) AS v (username, full_name, email, role, active, temporary_password, created_at)
CROSS JOIN mock_admin
ON CONFLICT (username) DO NOTHING;

INSERT INTO officer_communes (officer_id, commune_code, assigned_by_id, assigned_at)
SELECT u.id, v.commune_code, mock_admin.id, v.assigned_at
FROM (VALUES
    ('officer.010201.a', '010201', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010201.b', '010201', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010202', '010202', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020101', '020101', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020102', '020102', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.170101', '170101', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.170102', '170102', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.220101', '220101', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.220103', '220103', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.240101', '240101', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.240102', '240102', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.010202.old', '010202', TIMESTAMPTZ '2026-11-21T22:09+07:00'),
    ('officer.020101.new', '020101', TIMESTAMPTZ '2026-11-21T22:09+07:00')
) AS v (username, commune_code, assigned_at)
JOIN users u ON u.username = v.username
CROSS JOIN mock_admin
ON CONFLICT (officer_id, commune_code) DO NOTHING;

INSERT INTO camdx_transactions (id, data_source_id, received_count, accepted_count, duplicate_count, rejected_count, received_at)
SELECT v.id, ds.id, v.received, v.accepted, v.duplicates, v.rejected, v.received_at
FROM (VALUES
    ('MOCK-IDPOOR-0001', 'IDPOOR', 6, 6, 0, 0, TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('MOCK-MLVT-0001', 'MLVT', 13, 12, 0, 1, TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-MLVT-0002', 'MLVT', 5, 4, 1, 0, TIMESTAMPTZ '2026-12-09T10:09+07:00')
) AS v (id, source, received, accepted, duplicates, rejected, received_at)
JOIN data_sources ds ON ds.code = v.source;

INSERT INTO idpoor_households (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, card_expires_on, assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, commune_code, content_hash, source_updated_at, created_at, updated_at)
SELECT v.*, v.source_updated_at, v.source_updated_at
FROM (VALUES
    ('HH-010201-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'POOR_1', DATE '2027-10-07', 'COMPLETED', DATE '2025-10-17', '01', '0102', '010201', '01020101', '010201', 'mock-HH-010201-0001', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('HH-010201-0002', 'MOCK-IDPOOR-0001', 'NOT_REGISTERED', 'HOUSEHOLD', NULL::text, NULL::text, NULL::date, 'NOT_ASSESSED', NULL::date, '01', '0102', '010201', '01020101', '010201', 'mock-HH-010201-0002', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('HH-020101-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'EXPIRED', 'POOR_2', DATE '2026-10-12', 'COMPLETED', DATE '2024-10-02', '02', '0201', '020101', '02010101', '020101', 'mock-HH-020101-0001', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('HH-170101-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'AT_RISK', DATE '2028-04-24', 'IN_PROGRESS', DATE '2026-11-11', '17', '1701', '170101', '17010101', '170101', 'mock-HH-170101-0001', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('HH-010202-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'POOR_2', DATE '2027-04-10', 'COMPLETED', DATE '2025-01-10', '01', '0102', '010202', '01020201', '010202', 'mock-HH-010202-0001', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('HH-220101-0001', 'MOCK-IDPOOR-0001', 'NOT_REGISTERED', 'HOUSEHOLD', NULL::text, NULL::text, NULL::date, 'NOT_ASSESSED', NULL::date, '22', '2201', '220101', '22010101', '220101', 'mock-HH-220101-0001', TIMESTAMPTZ '2026-12-03T04:09+07:00')
) AS v (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, card_expires_on, assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, commune_code, content_hash, source_updated_at);

INSERT INTO idpoor_household_members (idpoor_household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)
SELECT h.id, v.position, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, v.full_name_en_encrypted, v.sex, v.date_of_birth_encrypted, v.relationship_to_head, v.marital_status, v.disability, v.vital_status
FROM (VALUES
    ('HH-010201-0001', 1, '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('ad4a51e308c640ebe185f66fe703ddfcff2d10a7bf0a0bb83c3928b051f5f331375771969462fc3b', 'hex'), decode('b868b64441e1e50ec37d572d84105c9d3d2274869db3f45114e8874b284490589adf110162425cf24d8d1c9d4ef623232356', 'hex'), decode('f0835a4f5956ae7a1b04554195ae0d076064ce51ad5ee335721ad01c4bda6c8a68ce64ab', 'hex'), 'M', decode('c6b65d535faaa08a0d85e3805747725e7fe94b655a4bb4ab750108d71986b8e3dc2e392bc88a', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-010201-0001', 2, '449d1e911b8c0b34280cc85f78bf50511cb19b9978adf4d016cdabf752786e62', decode('ecdeb21f6cae29e243a4ce64ddc10df485db8c6919cd7d062f4e3f91bc9d7e0972b71b5fcd0f5356', 'hex'), decode('54449372eb95d4c8b61a95384c434584f887175f4a6a52df48b965d218d41e5141b40eb1b715a7943e892b539473834d9112', 'hex'), decode('114d25912f6a186539152a064441b6d79a59d55a52f3e334b0253e80d512c6937d35a5b0ccde', 'hex'), 'F', decode('07ae8c2b9a4694161cfb20da620fa9460c34550eb88653288054e14c6eb9ba25429be87e12c9', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-010201-0001', 3, NULL::text, NULL::bytea, decode('2c473dde374075586ab6c0f81686146167a43e3d21a17e43247a081fb1422498ac66873f4c2bb65751ac3dc0c030864e9c24cf6605c7d6c79d53dd', 'hex'), decode('479496ef0513b415c97e7dc23c1a20f5893f9c6cdd9cdb3ead7becb79787224d477823199e04', 'hex'), 'M', decode('e902b3a83eac5cea1949c697968ee8aad832cdd4d0cf4f4d5b6c2b66be84a13a72f6752c9d63', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-010201-0001', 4, NULL::text, NULL::bytea, decode('d8338e80fd5bb3a24c804dcd4e14713b5760af170a3ebcb7237b5fec31c6117a8c9d4f749bb67236b8dc5fb6b5ee2578dead84f4f65bb792959b41523c3d', 'hex'), decode('7b031630e8d2f2d78e9ec891c80cd1b47f50fcde438b23a17f4c6454ff082d14eb5dce1400ecc1fd', 'hex'), 'F', decode('3fe2630b43b8c610824fd5b556ca94d280098d43b470a9aec86644cdfd1f93518f72e182ea7a', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-010201-0002', 1, 'fc590034a51d53e8ec23e115b5b08b6cf21c9694a14dcc0e6d8fa25f323a4dad', decode('28df30897bedb4969d26ea094e1d2a14246ab8b2d8b884822855c3e2145a57faaa977c90879531d0', 'hex'), decode('ce07bdf7b5c726c1a2d97be294a58eb6aa8e93933abf26b3ad05fc7e224271c6af422ac989fed049d05f26afc3976efc37d333b89e', 'hex'), decode('ee4c06f58f555e5d62525ff1d5c32e5d0fd88c7eda00570fcdc83052b1e8a35f0f0ed8f2e4f7', 'hex'), 'F', decode('f7f21b9c8ea12c7af46e4b503bce800e788b9b1a08cde718e852b7c73ba2b024a0c24ff23f25', 'hex'), 'HEAD', 'WIDOWED', 'NONE', 'ALIVE'),
    ('HH-010201-0002', 2, '022abebb2df4ba05478a44e19fa3a6d9e95f91b7ae40dd6d36c5e0265bc12e45', decode('404294f83fd0b5cd14a825a7850cb5259901fbc81992c8a440009b3aa4fa6c3cc6a469b7b720392b', 'hex'), decode('3a18df0e18ef42c619d3aeb5c736530b5cb14cda416b5d1d2461d221c9cdc2c9c53f6ae89ca453649be80b7cde392ad1c43d2fe5b1c614bb7c65c28c680f', 'hex'), decode('c142b396a459e11487d0dfc5293554acab293e9de5412dbda7ce5ecf1f5620da5ab417b3392f12db1ed6', 'hex'), 'F', decode('eea44abaa9580d23870ab1c9c5da4ee944d91b91b59d4375d398f7b8e1e57a92d99f1c426cee', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-010201-0002', 3, NULL::text, NULL::bytea, decode('f52c03e8304ce5a5fd02aa8b5fe587b7629c840e4c2bba5db660506a63b1cbfbdc1de4d7876897973d634ba28cde48ec860d9a885a792b7b', 'hex'), decode('5fbe64ce87f284b8632baacf4aa0528128bf269d8981ec4a8d3d937531b9dd61a9c4d9dd557b', 'hex'), 'M', decode('56c80b9230675b62e12eb85c754754e2ef2369ba9a010383b99aed3d13d22ca8556845b740b9', 'hex'), 'CHILD', 'SINGLE', 'SEVERE', 'ALIVE'),
    ('HH-020101-0001', 1, 'ddf1a6ed7ab2baaa236e18bd957e6fcfa6847f1e6a4efaaace9aa73e00f1506c', decode('5ec227319b92f332a280d4a7cfb867b415b3c713828e73d1096fec6e491ae8f71f86c8b665de5ffc', 'hex'), decode('cfd46d159a7b8272fd0976c38cfcccb5ec30388413b921f5836bed9a9fb75de4339a7470fb914bf7146af62994b8ebd83de45d267d', 'hex'), decode('77d9bc501e9ced59a095c8f9a0797fe21e211eacd898f78b91e5b1ee0c73b3a81e7ff1a669', 'hex'), 'M', decode('d72cafe8698b876f9d297caa35e8e608b7c5b6e3adc55623963cc9f605dcecd92445eaa2a77e', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-020101-0001', 2, NULL::text, NULL::bytea, decode('85ad8cfa81c7415e6aaf9d342ba20cd6907db6929b26de4a1710e96d290a5fef0097ec9a214cb5b7b78d55cd06f5a83b5d44', 'hex'), decode('c81d545122348a3b473f4c19b0e86848a1a1c629cb409e6596700f69a55a4719c5003d4236a0', 'hex'), 'F', decode('20f1d70b846141f566e5b835e77b799863268206c6558ce96152e1b47950db21a8f18c5b4114', 'hex'), 'SPOUSE', 'MARRIED', 'MODERATE', 'ALIVE'),
    ('HH-170101-0001', 1, '689313bf71bb4459327e620042a6e79f5a47a3ac80846caf411738cd6fbf7f05', decode('633f87bd0cd21a2aef74d8983c4374a98f592a7b73892bf2aa11ccb31f0c01e8b2a97131203b17e3', 'hex'), decode('bd6fb21005fcb491989cc470959bd764554ecd22aceda7b516f2aa93f76f43d5a5a964e77b0a2c69c4662185b31dc7afeedca8c4ae6b3c53bb1ed8449265', 'hex'), decode('ceb029b92ae99008c35a0f3f5c8f30113ec990d120c935fc9215c48d21fd9d92cf9491bbf1f6505102', 'hex'), 'M', decode('41eb6a826ce90456dea656c3070b8133305e3fe9ed140e4d4ac44c6d9258d535ec187c09098a', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-170101-0001', 2, NULL::text, NULL::bytea, decode('4158c626051270a153cc7ad4c5454dd365d00b05585d8a5e37c51c317d921811aef8e62443cb18b6a343e69560179fa6492e97ec9f4ec0974de3154ec0c0', 'hex'), decode('0dea0111014992617a6f65eeb6aba0b9c46bc220bf26446dd47189a6ab491e49c57d142a1692e6', 'hex'), 'F', decode('88b6d6077620cf16de49543eed983a67d16a40d6169f5033b5fc7851895a0fb46b22ec76e2e0', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-010202-0001', 1, '75e1ed331caa76474777ded3b1fd85bc4b5b68cdac642fe39c3aab0ff03ea1d4', decode('3265c0526375f90fc1dfa308d454434e156cc2dfc4ed4916818edb6e4388c98c43bb143c44f0e16b', 'hex'), decode('beb311c134376a9e60cf98c8b76a9bd8b8965948b1673610949d5f0ef672dddd9faf7f49e798338aa1a0ea43e061f9b1a917', 'hex'), decode('f788575b678e3909d3ef25694fab4c9e347100db8924dc2a7fd89445c51a199b9972662a9a06', 'hex'), 'F', decode('82a4700e021af5bbdacbc33f5415fcd415e8e40490a7d325e29e0e3618c46a578bfa5f76a355', 'hex'), 'HEAD', 'DIVORCED', 'NONE', 'ALIVE'),
    ('HH-010202-0001', 2, NULL::text, NULL::bytea, decode('7f17647874649efa2a21a80754312092962c8fc66d93c33f1e22e41819105b9dfec120be66b34e2cfe21a88f9c8d6c68c0ee', 'hex'), decode('1a9e9e6b532934464e329464c0ee99eedcd62ee4f266ba30b5b0e8600fd9223b5a991288c5d80dc3', 'hex'), 'F', decode('7af44fad4a90ea993d452a700055dde096f40aae9c5d1e1b5478105266816c1d25b3d028242c', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-010202-0001', 3, NULL::text, NULL::bytea, decode('273684b54157c79fd26c230503f22872dcc239ff17c2401177cceb5e10d4715b8c5e180cef70f46226fec7133b3995f4a28a76592f', 'hex'), decode('f4d435c2ebe6eadb77b6c0f2e6637dd2a79a9def804e443e36edcb7a2d3fb2d52166d1f37b30ee3e', 'hex'), 'M', decode('63e4cf34e8889a6ede4b87794c3611a26cd35863ad512d192c8620766b2f04cf7e8505bdc533', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-220101-0001', 1, '7555cedaad8b787ade4b59891e4d31936f7efc3504cea5d0b0c2005783ddb24c', decode('16c14594d4cfecd6547d002bd4c3c2f31df2359278da47c6b6fa093e374f5f7e52034ac186ebab7c', 'hex'), decode('d067107130a8850db29b1100b27619204d3f08981141c9dbae314d169b68848854069bb12c96c0dd297b9aeec738cca121e7e9d682', 'hex'), decode('5386641f7ced5d087c089de3323c2dff42de62ba3daf639e4c276d2f8898cd286842f8871a', 'hex'), 'M', decode('76b0295e220e046e7771882483c231e67ec1d1ee301317fe7ac5c7376ec41f556120e3d7356d', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-220101-0001', 2, NULL::text, NULL::bytea, decode('00b89db36c8ddcd98e2c14cea3af592acb00ee3e86c7731a4ff2ddfff8af29a7089598b37005278ec4ee8729008134c571d4', 'hex'), decode('13081004013316774ab60c17fae622386c9c8f39d413d1a4d9b902b8713d49c18abb130479941e', 'hex'), 'F', decode('daa4b8a93707db950dda98150ceadc32d023f348c9d5984b173c60e7c3483030078f5ce915b2', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE')
) AS v (household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)
JOIN idpoor_households h ON h.household_id = v.household_id;

INSERT INTO mlvt_returnees (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, village_id, content_hash, source_updated_at, created_at, updated_at)
SELECT v.record_id, v.camdx_transaction_id, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, v.full_name_en_encrypted, v.sex, v.date_of_birth_encrypted, v.phone_encrypted, v.return_date, v.return_from, v.return_reason, v.employment_status, v.reported_province_code, v.reported_district_code, v.reported_commune_code, v.reported_village_code, v.address_line1_encrypted, v.commune_code, (SELECT vl.id FROM villages vl WHERE vl.commune_code = v.commune_code AND vl.code = v.reported_village_code ORDER BY vl.id LIMIT 1), v.content_hash, v.received_at, v.received_at, v.received_at
FROM (VALUES
    ('MOCK-RET-001', 'MOCK-MLVT-0001', '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('8ff030f1fcdc9247ece551b81e83b93f1afaf715609eb5cbe7755a0f98be83d88a5f4a0c5d3c86cc', 'hex'), decode('235855c06d5abf15b080f9ae21089501d7c76fb748b8b12f946f5b49016856ec68097a22ffb2eb97975b8b082adc0f626ac0', 'hex'), decode('a29f2b762bfb686514dfc892f8f46d47f17307ee02f46fc33d3fe51cfe042ccfbd570bb5', 'hex'), 'M', decode('c7a0a3080d3eb16c30b77a1a8488b7b8f9a4b3ded7ae58ca04871068ff5913a61eede4c947d0', 'hex'), decode('01c16ea565a1409969eb731d4a712584da63e71b21188d18d803a65400e1ca76a91db0e894', 'hex'), DATE '2026-12-02', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '01', '0102', '010201', '01020101', decode('fc73e81d696319f208ecd4fde375523ea24ef43ba5ff21ab50724f0008256596824cf435f546fc61aa985ca1ecdedb6c3e8c', 'hex'), '010201', 'mock-MOCK-RET-001', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-002', 'MOCK-MLVT-0001', '022abebb2df4ba05478a44e19fa3a6d9e95f91b7ae40dd6d36c5e0265bc12e45', decode('3039c49ae4bd37c8db572b884ebc05d112574023ce15129baa00e8a31e20a9d72be8c1784305649a', 'hex'), decode('0bd3ca7b5353f9b1578d8d95ad52500378f7957883857fb5ab9a055f41073afb5aecbbe8652f13d817edc7fad15b1de0dc83ce848f3a5c2480c14a3bcabf', 'hex'), decode('75820cbf0f8f1466531e3ba3e2fda1c8f0119f1dfa48f53f885120a8f0c4bb31bc01d63a10ef021fcd46', 'hex'), 'F', decode('05a0e08b2e7b5543f840a3ddce713886f084ab72cc41906c0b4d51b670c531c779624fe5d5d3', 'hex'), decode('4e68ed1df3e4f33d69dacb3a0da0f5d1cd08a296b2adbcce98a2e7c1d5f4c6b54169b16ca8', 'hex'), DATE '2026-12-02', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '01', '0102', '010201', '01020101', decode('9b13a33b038be9264484638dc632c867e6ce0e2182fce95c2a330ade4fd0774602085bd55a0d99622db65815cc', 'hex'), '010201', 'mock-MOCK-RET-002', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-003', 'MOCK-MLVT-0001', 'e81eb6242dffd73aefd0f5e5cd593027ba1165d5d503c4fb42309f7eb7a5f66d', decode('b8c60a417de112e8ef3c429db93b39bf97f03da728abf7eb59232be706602b9d2ddc5d7a399495a1', 'hex'), decode('d912c28527049a6b622ea762d9130bdb2693f06d4e32b5fde27b02c5c835e78354cb8d5de2718a745a3e4ccecaf066e0d0fe', 'hex'), decode('8fe87a3dab7dce23a23950bd1133057f73b15147e4a5c6f70b36cb6d72ab361f42567bee93', 'hex'), 'F', decode('b70913d5741b00366490fe815a499c165034aafa1f5a3925c4fc3f1939229bfa1536da43e4f0', 'hex'), decode('e483fc2bb3c12cac5d41d62030282c194d6a6f746e4c252522d126f61efcaaf61e5995becc', 'hex'), DATE '2026-12-01', 'MY', 'CONTRACT_ENDED', 'UNEMPLOYED', '01', '0102', '010201', '01020101', decode('dc7a7a2244cd013327e11287975b6a4836b23d028f94ad64dea9ef6fec3cdfb96473532ae0920e68cb635fe44fe79ff53d908ef195', 'hex'), '010201', 'mock-MOCK-RET-003', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-004', 'MOCK-MLVT-0001', 'ddf1a6ed7ab2baaa236e18bd957e6fcfa6847f1e6a4efaaace9aa73e00f1506c', decode('1859b66b62589a4c0e15d6c16feadf424a1718cbedd3844e3bdce0a26b2a98c685f01e1a4bc0de80', 'hex'), decode('87386a067ee36f44c4c86b021111f1db2bfdd40d602dd77c243f3a31032e0c9c9c9e11029a7683e8fb9154f14f4921921f8aaecbde', 'hex'), decode('b05e8662bbaf0bcd578fa469434ee7898e173743983ca368093251153d0448094a80d7e0977c', 'hex'), 'M', decode('e8949c678777853a0f636e5bde812b4bbea383d41c9739c513824c9659cc5248a0538e7120f6', 'hex'), decode('fffc1c842c7dd1ed1f638385ab4c12da4545e441e3bb56c96deff8574a67d4ab97bad34ae4', 'hex'), DATE '2026-11-30', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '02', '0201', '020101', '02010101', decode('2d7a0a8982af8b998b7ab8430782c03279c496d6fe09eba9a54aa240f8bc2b4b1f75dd3ee5285fae1921', 'hex'), '020101', 'mock-MOCK-RET-004', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-005', 'MOCK-MLVT-0001', 'f5624047f9cd61fdc3d04c8f7ed3aa174f13847cf9f5aedab1572bba464503c5', decode('41d9ea88d1de19c4b6956e7b48f9c02d06f707beb970f00ed7a69073865af780282e777a07f3143e', 'hex'), decode('f3da8dc5b7564a511a4f7b27d02fdd7043b51d7634007b420522c98365ce9bd90087d599e593c54b2e2688c9a70f40c7408c', 'hex'), decode('8df90a3618eb446ce58e6df31365574dadbe8d40522236b8fa1a44241809bc352327c58dcccbf0', 'hex'), 'M', decode('c169c6a6723f7b39e62481d619ecb42c82a9b0e934f99cfbfd9db6f8711675e422698ebf4e0b', 'hex'), decode('294458de58310247938bce2e250b49f851806358976ed9cc8a15faf466b864579a29709f37', 'hex'), DATE '2026-11-01', 'KR', 'DEPORTED', 'UNEMPLOYED', '02', '0201', '020102', '02010201', decode('e4adfc6dc18305a93b5d5ea1042a8390dd6c187c0a792087bc0f98796b4b1b7a64a2edd4cc7c43c03858e61fddeadef6272b', 'hex'), '020102', 'mock-MOCK-RET-005', TIMESTAMPTZ '2026-11-04T10:09+07:00'),
    ('MOCK-RET-006', 'MOCK-MLVT-0001', '75e1ed331caa76474777ded3b1fd85bc4b5b68cdac642fe39c3aab0ff03ea1d4', decode('dad6ec7b2d33bcec63196af202b7016a7ec4f9e28201f47dc6ad954e134f51a2de5acc439811e2c3', 'hex'), decode('d9a19c3df217894212397631c70b32a774848ce3e4cd5885c7fa77356bc78a101c3637f687047e926fb67425fb834d4ddc0a', 'hex'), decode('a11cd9b53fc823bbb2f2f7799f0fe4dad8c14dd0fb5bfb26f2c15e916a5a6daacde06fbc5496', 'hex'), 'F', decode('04fc1a62dd033404fe4d33b963a70dd1f4e5b4f149e5789d4424952cc15a85bb9be12026a826', 'hex'), decode('c70a9a80df0fd4ed8cbcf6a25325e1ced862e20036025ad24084588c61aaeb85d0e3334654', 'hex'), DATE '2026-11-29', 'TH', 'FAMILY_REASONS', 'UNEMPLOYED', '01', '0102', '010202', '01020201', decode('4c7eab8d9534099b2f801d2836b769baecfaf42a338a29cec1dcc045a1f286f5bf74674fb591095e29a26dc17666', 'hex'), '010202', 'mock-MOCK-RET-006', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-007', 'MOCK-MLVT-0001', NULL::text, NULL::bytea, decode('f8c925e4f5016dcf0a18e2a1a4ce604ef61c3c7054a7c7fb45adb063e7f85bad356a0c00bbd74be0e58e5e2600b239fee25d682523', 'hex'), decode('e73239667153eeb73d84d0aeb5d2641eb89a5f94dc671615db7fa60533ba7a253a775159c68e', 'hex'), 'F', decode('8e097113065d9cc725ec901abea9441cd3b132335583e4a00c9a77537658c711fa97a16a150b', 'hex'), decode('3fc45e0ebd876848ba80be1a047da5b93de89f180d7fd941c3c7c016d16e1e36d6e94dee0e', 'hex'), DATE '2026-12-03', 'MY', 'JOB_LOSS', NULL::text, '01', '0102', '010202', '01020201', decode('a241178cce8a86739b4a35f6440072305d7fcc1fb775e084c9892896fddf6b3a622e455917fcd3c1f352965f4ba87012bc', 'hex'), '010202', 'mock-MOCK-RET-007', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-008', 'MOCK-MLVT-0001', '7555cedaad8b787ade4b59891e4d31936f7efc3504cea5d0b0c2005783ddb24c', decode('7b5b47de95e8547e6c2d2f7b1829e25379e3adfe0e7e427e7961fa21e7ce10caf61bfc3f825ee450', 'hex'), decode('eae42e2ea8cc76b671af8dd61c2970e5ebc4f9310326d111f8a44e82d7586f2ee02d1650be759d2b1c9988edfedef6138a537b9fc8', 'hex'), decode('54887ca280d1f5fa8d97af89515020aea3b3c5a99efdbdb8fc87a03ad571a6270ffcfea7fe', 'hex'), 'M', decode('5236597d902163b11ad1fcb1c215097f64c206650bffdd079caeeb4331b539a7b9534f7185c9', 'hex'), decode('435510d92f046c78916623efac826c937ab2111199f28c90866a0b495b0b7bfd8705d7db7c', 'hex'), DATE '2026-11-28', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '22', '2201', '220101', '22010101', decode('57346655cea4b27b0f09e1390a21ab6c3a75e9a85c7c16e06e86cf54e50f07549b029463db16ca0b13d3ecf7a7bf99', 'hex'), '220101', 'mock-MOCK-RET-008', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-009', 'MOCK-MLVT-0001', '093ec24a3fde160370005f921ba78b97e49ea21b3182a29758bad466a56d8530', decode('c8152018b787798aa3871bcadea28eee5a449e7bdc2e533c998613dcdea7fd8ee6657336951e4229', 'hex'), decode('3d04cacb2fa3ff3615dfe9655341274d9cf32f8273d95dcb4ee08d6a2ff879aa7c76113d7eabbdeffe013d9ce7e42747273b29f5bf5012c6', 'hex'), decode('4c337cdd41eace4ff83430b6da6d8a154111f72772fc07e316302f5c3c4ca2ce203ce177c1be46', 'hex'), 'F', decode('c7d44ca092f34952b8ce701ef1f4fa3abbe90a1312ef19a41af2a6ed59e858dc7ce1d329f4ee', 'hex'), decode('54909b7a51829d30989d00f8246bce71b2f41bdd78385e4833828b6f57bb8fec5f1cd8e984', 'hex'), DATE '2026-12-04', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '12', '1201', '120101', '12010101', decode('ffccfc133d9075fec59e44f7fe79e962dd0f25b282396eef2b498fc9d41aeeafd36dc2f93c200ad927c4756c2417', 'hex'), '120101', 'mock-MOCK-RET-009', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-010', 'MOCK-MLVT-0001', '689313bf71bb4459327e620042a6e79f5a47a3ac80846caf411738cd6fbf7f05', decode('2210abad98d3fb9507332fd61a7df01d567b610e3c853c4e3a95541a644e46efc40781558d0e143d', 'hex'), decode('9ef53d9b511c50a903ffec16d16b4c4217d320e7230d9ee9ce39f1eb2178c0e9e340ac13ffb0f67dfa5a92890c8349b5ea04dffd75bef8687c50e462eb05', 'hex'), decode('2a3b6e5d1f628304a373772d7cb2380f53039a322e52d0721efe6ca1d8a0648265caa99d917a4b8fd2', 'hex'), 'M', decode('1f746dd41cff44a669beae4c9981218c393774d81c03656b6fc719fdf719f923546c5503fcc8', 'hex'), decode('8b914045f0c3d2aa936d7fbef697ebf10e16044d737d49aedcaaa71fb0069cd199a13df10e', 'hex'), DATE '2026-11-27', 'TH', 'CONTRACT_ENDED', 'UNEMPLOYED', '17', '1701', '170101', '17010101', decode('bf2b290a0ea23b7d7350f8026c723bcb4a9c31852b022e2f5a6543e0b5ad037826850f4dd553510a94a3466dc2309e514f953d', 'hex'), '170101', 'mock-MOCK-RET-010', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-011', 'MOCK-MLVT-0001', '365ab4e2cfde4e48bf9595ffb49d4ff91444d9a7b6900ae55e5f02ca38e085a5', decode('b2404862dc40e43423915afc7d7dbb11a47a56078311c9b71f4938fa6fe72ea8e1bc008b77d59377', 'hex'), decode('1fffff7ae96297279e8ecdf33730ae6ed749b0972d3d05f0c5ad9d215c10b94cb83c9489fb2946890ba2817362c545028511ac32e4', 'hex'), decode('75b344c3fa9664c6fb6754dc60bb3da9e6454fcfce5d5bc9a1ed49fcb21ca126de040079f8c494', 'hex'), 'M', decode('14920136660edd6601b6bf4d935a4158e5850b01ebcba88fe80fbd4b9731b92f59561243050f', 'hex'), decode('b16767fb52f2dcde9e68032d55542a430cd8df5e85ff60879e29598cb0135a0c5529de4e85', 'hex'), DATE '2026-11-27', 'TH', 'OTHER', 'EMPLOYED', '17', '1701', '170101', '17010101', decode('68dbc358c41d38e21f1f0ce380c80df99caf5f1dabe15035422c9362618c7f91cd6fc535b0', 'hex'), '170101', 'mock-MOCK-RET-011', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-012', 'MOCK-MLVT-0001', '9704cfc01a2ccc837c53ef9fbaa221c1e6088502024eddeba1ea1d4d2f84d449', decode('d31c5635605b177a3451537fe1d82ffcb297525a0193c7f80c527438ab1e8abdae4951ed8db6b236', 'hex'), decode('e9178cc777ee19ce38503bb8b1c10970f7789570cb63fa41b4b17cc27892e6a11014023fb80f164a1f9c1dec2553dc2483d3ece781', 'hex'), decode('2c5cb9fbf93056a1a4c22fc7a1c86bef02f26f977136cebd8c47cb17a41565077a9e7ee32ed41b', 'hex'), 'F', decode('04b2e75bb061559f942f13dba00f62d770d3db603e0e6eea0425c8b208b69f852dfea60bab89', 'hex'), decode('73021d959ae1a0b2c829d6bfda9706a6c19e3efa89e4d48233b649011edb760fc4a8f532e4', 'hex'), DATE '2026-12-05', 'MY', 'JOB_LOSS', 'UNEMPLOYED', NULL::text, NULL::text, NULL::text, NULL::text, NULL::bytea, NULL::text, 'mock-MOCK-RET-012', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-013', 'MOCK-MLVT-0002', 'f5624047f9cd61fdc3d04c8f7ed3aa174f13847cf9f5aedab1572bba464503c5', decode('a58485a6fe7669dc148e68df6447e34236bb701e79531d78446d40486b6e6fd4264769e818bd2114', 'hex'), decode('5531442b8853263965a1b477555ec43b20569a801631821b60983174bff0fbb57c3d1cf9952f2757e964da67f1388ca31bcb', 'hex'), decode('ea2773b3aea3e0f106d721d97277d3378bb8abb7e933dac881e1e531b6e200890e2d55ce645897', 'hex'), 'M', decode('f42bee882dbad3ab3aa465782314ac7458b9c89641c729254775d29426eec01abb0318ecea5b', 'hex'), decode('c0b6d5244f2f2d2004eac95b346f552649f3cb6b5865d566c9f93dc5dc108434ec95a216ca', 'hex'), DATE '2026-12-08', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '02', '0201', '020102', '02010201', decode('66975e79a884f4eb9e2db556fe4356fe2dce6298b675af55f041cc2226b48f29b22798d39fa1bbaefd0b029509645805cd3a', 'hex'), '020102', 'mock-MOCK-RET-013', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('MOCK-RET-014', 'MOCK-MLVT-0002', '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('7d081e980f354b52ca9c89b8e37cd21cc349ce281aabaadea01dd5dd176411be06dc1603a15cc5c6', 'hex'), decode('f4b984b374bce53be65db5ea4358795b793bcd7907b85b20b77635c2cc2d397b3b7a9e88f594b3f650e399bb6beaa19267f9', 'hex'), decode('d7405f3820ad07b7e1d601e2206ecb8ca6b6ea7c01e47caeae80bc18e682c0e3c85d2bb4', 'hex'), 'M', decode('fa105258a9c8938fc6c08ca5b2e6845a3dde68c6972e176114d269a8a72abc0ade1a3342a6f8', 'hex'), decode('7cb8c4cc70aae5b74b6ea8e8d21ae0b0a817bbc1c32535f704dfd33526200b9262ad5b0d11', 'hex'), DATE '2026-12-02', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '01', '0102', '010201', '01020101', decode('0dc97b143c13252535d7adfe2a5669ac50a54c85cf871eb9c9ff019640b799ada42c11da3cde9b104955912eae7823d8a5a4', 'hex'), '010201', 'mock-MOCK-RET-014', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('MOCK-RET-015', 'MOCK-MLVT-0002', 'c520483a5848a61fd21580be9ac67b5e3ef4992d18ef91fc646248d18ff78368', decode('92d91539d494eec980b9e602accfddffa55a63bb0e565ac396eeb4e4e8e1cc9bc00c84b8012b3afc', 'hex'), decode('496796df538593f32bc7bf2ab9e6a2e9070873ed5eb14eeda14c6a08a75c9ee667ebee996c1bb44b05e6c6317c71d7d0685d', 'hex'), decode('f7150721df3afc66cd33edc9162815441d97ac19ee07094c24a3b25519fa8186616844700e517b', 'hex'), 'F', decode('89c53e190d89b02daf880cad90255cc1ab6a77ecb5db22a553cd6c729ce313c4fd428477e414', 'hex'), decode('babea7fa8dc35c9d51f68e1906ecd3bdd76c48ddec9793f261ac800c2880eb40e8e43c57a2', 'hex'), DATE '2026-11-21', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '01', '0102', '010202', '01020201', decode('10a70c1d08eb4587add4f5573e53b14af9d9eac390347da9742cab4e64f39dd1219fb4c56d07009be910d5101c', 'hex'), '010202', 'mock-MOCK-RET-015', TIMESTAMPTZ '2026-11-25T06:09+07:00'),
    ('MOCK-RET-016', 'MOCK-MLVT-0002', 'd6fa558a0ccdcbdd06ed12ac684587ab8169dc06802df0657c2cbb2fd77714e9', decode('4be3a7450d97d7257de0b3380bf757d89063bf4b15384ba51e979d6dcf13222c9c8d1d62ae50fea1', 'hex'), decode('61a54d451127b500487da18ca341d96293c58503a61e97a0188434373927e69478b9b57cecacca94998161e0d93d9e04f3e66bbb33b3a976', 'hex'), decode('23510ec5b0891b3954319eabed6c63aeb15b46da909aec0b555604803bcff62f4d77f2152d06', 'hex'), 'M', decode('1cbf319353bf01a3da5c1464ddce0523b1c2b29216c47f2d8324fb041939e8454710f4f26502', 'hex'), decode('2260820ff10d02aaffdebcc5a2c9b61f72bd5d358357c1d4f828f50950e679a180373a9d09', 'hex'), DATE '2026-12-09', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '02', '0201', '020101', '02010101', decode('28225fec9c910d373749bd1351ca865a0a9d6c90e8e8b3b75a80471412259edcef10049ec5d85a9e5e2303da7a33', 'hex'), '020101', 'mock-MOCK-RET-016', TIMESTAMPTZ '2026-12-09T10:09+07:00')
) AS v (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, content_hash, received_at);

INSERT INTO images (file_name, content_type, size_bytes, sha256, created_at)
VALUES
    ('f8318fa8-f8e5-4afa-a31f-a4cea444d297.bin', 'image/png', 7397, 'e922c82a3c8f9e0dba113978b06a98fcb9f4935345496281aa7df0222b252b7e', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('88af05fd-60f6-4d7c-a907-348a00003883.bin', 'image/png', 15870, '4eaa5e1370f8b51ae493fb891359436c599b0d8679319dc03fcc544141a6a61c', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('3f504beb-e1f7-425b-a3ec-a62f8577d390.bin', 'image/png', 11608, '1a26a901698d2e17189badf71db9df20ae2bdfe79e6f20d78d43d2ffab74efab', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('472b202f-565b-409c-a46f-4bd83e3dcffa.bin', 'image/png', 7640, '1e635440d5a5970ba6c507b712ad754b8a28bb282706b789337fd15c945c31b7', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('dfe73cfd-5d6b-4b5b-a134-d3d2023b0ff3.bin', 'image/png', 15972, 'dc73e4b9b2497bec0dfd5a49a18ca2362100b917f06a86b7405d9760ea1380ff', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('c3ce0ed5-6509-44fd-9fd4-71f279da0f93.bin', 'image/png', 7818, '2fd0ea73bd87bfbc8a0cc7366bca2036acc16cd76bfb6384f3d58fd2ef7a1314', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('c2108701-0743-4e7a-85fe-9cfc01555dd8.bin', 'image/png', 15763, '0b4f2215e4ec28b495c2a16659162461740d23f38ba9a53fd1321534ebebea7c', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('ce71f1a8-7dd8-45ec-9d49-430f78f302e4.bin', 'image/png', 11201, '16d1b98aa8137a5e74b54d4d66b956fb65168ce258d645dfb01bdaa62223a79d', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('16195b6f-11c8-45bc-b147-39da89459389.bin', 'image/png', 7704, '27b547ca7a50fd8275cc994c4ad6b39fff0e479d4f80f7932b51e159f7c0575e', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('3b2c5777-6832-4c36-8307-545e6906c80b.bin', 'image/png', 16403, '5fe4d012c258b3fba974ba8afe2e3403f23d11514864da50f94718bcaa66b073', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('c71d73aa-fac2-4cc7-8758-95fe44e2bc1d.bin', 'image/png', 11453, '49f4407fa2c70d99bf172b6283390eb1326eb2a4c8e17065e8a4999c73ccdcfe', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('552390f8-c027-4027-8c3e-340191b560c0.bin', 'image/png', 11990, '9166e129bc684a53eeddd93394b02c41e8084d51579426b38bbc4cce22330a00', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('1e4019e6-9ee7-4348-94b9-45ae4583bdfe.bin', 'image/png', 12569, '53d940ac01c8e66fd7cec51430f0fdec76e01fc253f57affd94ebe4e77658fc9', TIMESTAMPTZ '2026-12-03T14:09+07:00')
;

INSERT INTO person_documents (mlvt_returnee_id, document_type, image_id, received_at, delete_after)
SELECT r.id, v.document_type, i.id, v.received_at, v.received_at + interval '90 days'
FROM (VALUES
    ('MOCK-RET-001', 'PHOTO', 'f8318fa8-f8e5-4afa-a31f-a4cea444d297.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-001', 'NATIONAL_ID_FRONT', '88af05fd-60f6-4d7c-a907-348a00003883.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-001', 'NATIONAL_ID_BACK', '3f504beb-e1f7-425b-a3ec-a62f8577d390.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-003', 'PHOTO', '472b202f-565b-409c-a46f-4bd83e3dcffa.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-003', 'NATIONAL_ID_FRONT', 'dfe73cfd-5d6b-4b5b-a134-d3d2023b0ff3.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-006', 'PHOTO', 'c3ce0ed5-6509-44fd-9fd4-71f279da0f93.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-006', 'NATIONAL_ID_FRONT', 'c2108701-0743-4e7a-85fe-9cfc01555dd8.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-006', 'NATIONAL_ID_BACK', 'ce71f1a8-7dd8-45ec-9d49-430f78f302e4.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-008', 'PHOTO', '16195b6f-11c8-45bc-b147-39da89459389.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-008', 'NATIONAL_ID_FRONT', '3b2c5777-6832-4c36-8307-545e6906c80b.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('MOCK-RET-008', 'NATIONAL_ID_BACK', 'c71d73aa-fac2-4cc7-8758-95fe44e2bc1d.bin', TIMESTAMPTZ '2026-12-03T14:09+07:00')
) AS v (record_id, document_type, file_name, received_at)
JOIN mlvt_returnees r ON r.record_id = v.record_id
JOIN images i ON i.file_name = v.file_name;

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000001', 'REASSESSMENT', 'MEDIUM', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 2 Dec 2026 from TH after border conflict. Unemployed. Household HH-010201-0001 holds an active POOR_1 equity card, but its income has changed.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-010201-0001'
LEFT JOIN users u ON u.username = 'officer.010201.b'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-001';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000002', 'REASSESSMENT', 'URGENT', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 2 Dec 2026 from TH after job loss. Unemployed. Household HH-010201-0002 is in IDPoor''s data but not registered. Priority raised: female-headed household, member with a disability.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-010201-0002'
LEFT JOIN users u ON u.username = 'officer.010201.b'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-002';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000003', 'INITIAL_ASSESSMENT', 'HIGH', 'IN_PROGRESS', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 1 Dec 2026 from MY after end of contract. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.010201.b'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-003';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000004', 'REASSESSMENT', 'HIGH', 'ON_HOLD', 'CANNOT_CONTACT', NULL::text, 'INCOME_LOST', 2, 'Returned 30 Nov 2026 from TH after border conflict. Unemployed. Household HH-020101-0001''s equity card expired on 12 Oct 2026. Details differ from IDPoor: fullNameEn.', 'Visit the household and update its details for IDPoor.', 'DETAILS_DIFFER', 'fullNameEn', r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-020101-0001'
LEFT JOIN users u ON u.username = 'officer.020101'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-004';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000005', 'INITIAL_ASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'NOT_FOUND', 'INCOME_LOST', 2, 'Returned 1 Nov 2026 from KR after deportation. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-11-04T11:09+07:00', TIMESTAMPTZ '2026-11-12T18:09+07:00', TIMESTAMPTZ '2026-11-12T18:09+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.020102'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-005';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000006', 'REASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'VISITED', 'INCOME_LOST', 2, 'Returned 29 Nov 2026 from TH after family reasons. Unemployed. Household HH-010202-0001 holds an active POOR_2 equity card, but its income has changed.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-10T16:09+07:00', TIMESTAMPTZ '2026-12-10T16:09+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-010202-0001'
LEFT JOIN users u ON u.username = 'officer.010202'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-006';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000007', 'DATA_VERIFICATION', 'MEDIUM', 'PENDING', NULL::text, NULL::text, 'IDENTITY_UNKNOWN', 2, 'Returned 3 Dec 2026 from MY after job loss. MLVT has no employment status. MLVT sent no national ID, so the household could not be checked in IDPoor.', 'Check the person''s national ID card during the visit and record the number.', 'NOT_CHECKED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'MISSING_NATIONAL_ID', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-007';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000008', 'REASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'VISITED', 'INCOME_LOST', 2, 'Returned 28 Nov 2026 from TH after border conflict. Unemployed. Household HH-220101-0001 is in IDPoor''s data but not registered.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-11T02:09+07:00', TIMESTAMPTZ '2026-12-11T02:09+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-220101-0001'
LEFT JOIN users u ON u.username = 'officer.220101'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-008';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000009', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 4 Dec 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'NO_OFFICER_FOR_COMMUNE', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-009';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000010', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 5 Dec 2026 from MY after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'MISSING_LOCATION', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-03T15:09+07:00', TIMESTAMPTZ '2026-12-03T16:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-012';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000011', 'INITIAL_ASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'DUPLICATE', 'INCOME_LOST', 2, 'Returned 21 Nov 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-11-25T07:09+07:00', TIMESTAMPTZ '2026-11-29T10:09+07:00', TIMESTAMPTZ '2026-11-29T10:09+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.010202.old'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = 'TSK-00000006'
WHERE r.record_id = 'MOCK-RET-015';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000012', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 8 Dec 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-09T11:09+07:00', TIMESTAMPTZ '2026-12-09T12:09+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.020102'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = 'TSK-00000005'
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-013';

INSERT INTO task_returnees (task_id, mlvt_returnee_id, linked_at)
SELECT t.id, r.id, v.linked_at
FROM (VALUES
    ('TSK-00000001', 'MOCK-RET-001', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000002', 'MOCK-RET-002', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000003', 'MOCK-RET-003', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000004', 'MOCK-RET-004', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000005', 'MOCK-RET-005', TIMESTAMPTZ '2026-11-04T11:09+07:00'),
    ('TSK-00000006', 'MOCK-RET-006', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000007', 'MOCK-RET-007', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000008', 'MOCK-RET-008', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000009', 'MOCK-RET-009', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000010', 'MOCK-RET-012', TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    ('TSK-00000011', 'MOCK-RET-015', TIMESTAMPTZ '2026-11-25T07:09+07:00'),
    ('TSK-00000012', 'MOCK-RET-013', TIMESTAMPTZ '2026-12-09T11:09+07:00'),
    ('TSK-00000001', 'MOCK-RET-014', TIMESTAMPTZ '2026-12-09T11:09+07:00')
) AS v (task_number, record_id, linked_at)
JOIN tasks t ON t.task_number = v.task_number
JOIN mlvt_returnees r ON r.record_id = v.record_id;

INSERT INTO task_activities (task_id, action, from_status, to_status, remarks, performed_by_id, created_at)
SELECT t.id, v.action, v.from_status, v.to_status, v.remarks, u.id, v.created_at
FROM (VALUES
    (0, 'TSK-00000005', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-11-04T11:09+07:00'),
    (1, 'TSK-00000005', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Kantueu Pir', NULL::text, TIMESTAMPTZ '2026-11-04T11:09+07:00'),
    (2, 'TSK-00000005', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.020102', TIMESTAMPTZ '2026-11-11T22:09+07:00'),
    (3, 'TSK-00000005', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', 'Nobody at the address; the village chief does not know him', 'officer.020102', TIMESTAMPTZ '2026-11-12T18:09+07:00'),
    (4, 'TSK-00000011', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-11-25T07:09+07:00'),
    (5, 'TSK-00000011', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Bat Trang', NULL::text, TIMESTAMPTZ '2026-11-25T07:09+07:00'),
    (6, 'TSK-00000011', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.010202.old', TIMESTAMPTZ '2026-11-29T00:09+07:00'),
    (7, 'TSK-00000011', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', 'Same person as TSK-00000006; registered under her mother''s household', 'officer.010202.old', TIMESTAMPTZ '2026-11-29T10:09+07:00'),
    (8, 'TSK-00000001', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (9, 'TSK-00000001', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Banteay Neang', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (10, 'TSK-00000002', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (11, 'TSK-00000002', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Banteay Neang', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (12, 'TSK-00000003', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (13, 'TSK-00000003', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Banteay Neang', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (14, 'TSK-00000004', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (15, 'TSK-00000004', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Kantueu Muoy', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (16, 'TSK-00000006', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (17, 'TSK-00000006', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Bat Trang', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (18, 'TSK-00000007', 'CREATED', NULL::text, NULL::text, 'IDENTITY_UNKNOWN v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (19, 'TSK-00000007', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: MISSING_NATIONAL_ID', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (20, 'TSK-00000008', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (21, 'TSK-00000008', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Anlung Veaeng', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (22, 'TSK-00000009', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (23, 'TSK-00000009', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: NO_OFFICER_FOR_COMMUNE', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (24, 'TSK-00000010', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (25, 'TSK-00000010', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: MISSING_LOCATION', NULL::text, TIMESTAMPTZ '2026-12-03T15:09+07:00'),
    (26, 'TSK-00000002', 'COMMENTED', NULL::text, NULL::text, 'Brother uses a wheelchair; plan a longer visit', 'officer.010201.b', TIMESTAMPTZ '2026-12-07T18:09+07:00'),
    (27, 'TSK-00000012', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2, follow-up to TSK-00000005', NULL::text, TIMESTAMPTZ '2026-12-09T11:09+07:00'),
    (28, 'TSK-00000012', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Kantueu Pir', NULL::text, TIMESTAMPTZ '2026-12-09T11:09+07:00'),
    (29, 'TSK-00000001', 'RECORD_LINKED', NULL::text, NULL::text, 'MLVT record MOCK-RET-014 received again for the same return', NULL::text, TIMESTAMPTZ '2026-12-09T11:09+07:00'),
    (30, 'TSK-00000004', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.020101', TIMESTAMPTZ '2026-12-09T20:09+07:00'),
    (31, 'TSK-00000004', 'STATUS_CHANGED', 'IN_PROGRESS', 'ON_HOLD', 'Phone switched off; neighbours say he is at the border market until next week', 'officer.020101', TIMESTAMPTZ '2026-12-09T22:09+07:00'),
    (32, 'TSK-00000006', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.010202', TIMESTAMPTZ '2026-12-10T10:09+07:00'),
    (33, 'TSK-00000006', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.010202', TIMESTAMPTZ '2026-12-10T14:09+07:00'),
    (34, 'TSK-00000006', 'VISIT_SUBMITTED', NULL::text, NULL::text, NULL::text, 'officer.010202', TIMESTAMPTZ '2026-12-10T16:09+07:00'),
    (35, 'TSK-00000006', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', NULL::text, 'officer.010202', TIMESTAMPTZ '2026-12-10T16:09+07:00'),
    (36, 'TSK-00000006', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to MLVT: UPDATED', NULL::text, TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    (37, 'TSK-00000006', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to IDPOOR: UPDATED HH-010202-0001', NULL::text, TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    (38, 'TSK-00000003', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.010201.b', TIMESTAMPTZ '2026-12-10T20:09+07:00'),
    (39, 'TSK-00000008', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.220101', TIMESTAMPTZ '2026-12-10T20:09+07:00'),
    (40, 'TSK-00000003', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.010201.b', TIMESTAMPTZ '2026-12-10T22:09+07:00'),
    (41, 'TSK-00000008', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.220101', TIMESTAMPTZ '2026-12-11T00:09+07:00'),
    (42, 'TSK-00000008', 'VISIT_SUBMITTED', NULL::text, NULL::text, NULL::text, 'officer.220101', TIMESTAMPTZ '2026-12-11T02:09+07:00'),
    (43, 'TSK-00000008', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', NULL::text, 'officer.220101', TIMESTAMPTZ '2026-12-11T02:09+07:00'),
    (44, 'TSK-00000008', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to MLVT: UPDATED', NULL::text, TIMESTAMPTZ '2026-12-11T03:09+07:00'),
    (45, 'TSK-00000008', 'RESULTS_FAILED', NULL::text, NULL::text, 'Could not send to IDPOOR after every retry', NULL::text, TIMESTAMPTZ '2026-12-11T04:09+07:00')
) AS v (ordinal, task_number, action, from_status, to_status, remarks, username, created_at)
JOIN tasks t ON t.task_number = v.task_number
LEFT JOIN users u ON u.username = v.username
ORDER BY v.ordinal;

INSERT INTO task_visits (task_id, form_encrypted, saved_by_id, saved_at, submitted_at, photo_image_id, created_at, updated_at)
SELECT t.id, v.form_encrypted, u.id, v.saved_at, v.submitted_at, i.id, v.saved_at, coalesce(v.submitted_at, v.saved_at)
FROM (VALUES
    ('TSK-00000003', decode('0e2ad0ea0bc0a15273c80d758bb0feb79a9195e4106482b28d17461b13be945208c6470f13283e155493a1935364f4cdcc993c2f99d391a0a224b5d2c58d109908d6987e7659a8eb735d9e8d5d66567946db3036dca329bac2a9437868d7b73612338ac7f4bea2683ad59b72eddb5bae959c18cbe1943b254063e984b7b2cebb2ad237b0e28910c538991d522d0c1355e8d70cba9b191b8d762b0f92e6f2f21a03fa53e2fec9bda85911a6809bb55b47709a6ce7527c24ed75cd3ff59e1a92fbbb7038a648b761e2ede6ac703e1b25921027568ddc9dafdac45781bb0069411839566decc2a306f70033238df46ee9c180cf5d44caa9fa3a381a3dba6590b2e852a766af992abb24a80ccd35f6a093a116e381ea76b0517835fc84e0e1cc0122a8bee8130d722a9b9a756dfada309ad8e9939b8c04de65636af0a323686b857559da6a420430e6bcc7b479d1e6bf82f763e5e6927ad76be5b9a4ea07699be8e8583c478fb52aebe0f4242580f6c7a51de47eee86fa501d3a30f5108d82d6472fbb254e83e21ad523bca8569f57b9ebeb6f8a9056a33303947858ba6a98d3655ec514755073197d4e9f92d68e21b938394cbf59c11557873abd19881da548341453a0c380ee04b93b53f1615397014c40201f956c932bf308119a060a8ec4417ed5fe0e063ce1af542ab7e0f52e3db21c9cf6834e6d88f006b3e18803cde12bde2e226157a9d241e22f6f4b8c31aa015f06255a2a023ccfc8c7adf5b3fe428b061d7ac0667c71aad03b0ebd70b7211a47f3d993b26901b8ceb3dcc24ccf4cb1bff90d74e324984c5e711f5677471c66ee6e9d5e73af76bb57d629ca57ab89f2edfed1c48feaff590f782336cc86f92c42d36cbb2c1577430290dd76d7c5aa2420b8052a70fc73e4dcc7772ba037f1298c99422b3495caa1f7b172984f4fd91edd248a51daef5bf7d1eefc6ca2de9f8cad63766608723bcde571ded8e6bf99ec1752c9c8beb4dd9e', 'hex'), 'officer.010201.b', TIMESTAMPTZ '2026-12-10T22:09+07:00', NULL::timestamptz, NULL::text),
    ('TSK-00000006', decode('ba48404225e73a9ebd08b702cf7edbfc3aa9ced889446b73fc87af751da423de3af204f8a11baa4266c164aa520fdd222d8896d18e7a843cc50007d7a3533820da9e01d132bb49a6436ea92dd58effa85382542a84377d2e6f630d0a5d44fe5d3c221a48fbeb765b7f12a2ab4d4aeea24e11bff0b224925f85e6942dec7a9f858183ea456a26b8e6443d0c888eba0f5c64fa90722406b5d6a7066762dc1b7a24ecd2e6a5b9c8cc9330741b0e91e7259b6294e7a47bbdbc7ed876335c6e3aa1750b2c5b3c29b3cbf89552c7bc14b7ee069408b7f9f9f93cb7784c9972fa6396dfdc21e735e65f037ad99afaacc244a9d50db34820b26649dcda71c0374fdfbe1fc334c74ac661e51a29415acc20192faf76b58a2b9e118a0b55f7f14c52d3c02233623f9211042de86bd46bbce07ba0a13c213eaa060bdf244c90a8008214f5ce4abe6e855e467dcc75801795dc826a092921d3a761aa17aed4a6ff05676d158051425dcd78041c3368692f8b6b9a163f1e3fca8ae90d3b19c7fae377066b3695c13c99c59f84a8068fbe880bf4c241755db6dd6efcbd7e8f71d12789ea4899e62cf52daa2a0cb071d8093d16700fcd8455214833f1aff45607df3424ec792c39afea97aa5533d8b2bd13629fd4e5a4d8915112a4e7126322e1aa1a6b82390f78b8adb8132726ba587756b5fe0a386c93375149a51a115a683ca07b286d0baefe5ac98fd06fab16980be383f4e623e4ebf694edfe24458d8a313b29484486c8e5223588557c7a159e6285ea5adc6b2650848bbb7c373922d21811e2f0c75fbf0a997201b3bf69d63b8ef74c4b01c163e7659972cb1263f1884710f896a8c01cc676fc82845c482442f54f1c516d507cc1f0a4165127604c2692a6d446d6d3d1fa82de89c915d257f0a5af85f2dea8b262b25d3af811f2cb7ed8175bf27f0597931f3db02e70b85e0ee0b808d486e1245d7324756a60f3619e9516d477e9dbc9526e5506a4f84365349c6bd2d9106f63a89cedd1e8c689992eb1784cb58a6d6f6fd556a43f16607bf5060a250c52c203880c30ccc2dd15dbd2001898042333034f63a37cf32a1363442b5820551e7ec34d1ea9087e7d4de19c2235b8bfa6b42dfc7a23cb8f0dfd9aeab43d72e0422f027e0f8690ca3096e3ec84d1c890741732c8590026793986f252788d650a058c581e0b53cc62f70fe459d1a6c165d9599dabda8dc4b7affa507f5540d4969bb3447c9bf4405092362d5cd4fa743d1f43d2e2297f666debeaf987a959022771684fb193731d4824d7116c451b33fd944a0187f03fefacb8e26fbff1f8bf90b7e6329a7131dbd09f794e25e6b63f206124c29670c0e68dc8532a8243dd65c7a0133a744de06849f8b70a48d6a4bd00221024d8344ab8eca0d765331d6cdb947bb9af6bc516bc18f023ffbc8ae750283fa16505735a06f52bb9215b6ce72f7f0020861440ce4c311459cd22fc6c8d4cc12088fbab96b73880d23fb5fb239d955906b0282aef8a89760c91d2ac1e2f6111b7106bd861730792f469d272eeddb073c3fc5654c38af674bbea0325ff68ed84e950e4149e26b6fa0250c34507126a7620c6d3dfb2bc5c106c677c6986f3f6abe9813e41c3d2d0a059361218ed905c56b88b730b9af7715933d9f4ac7ec0687d768c76e8d22050cd261ccc9d99a5a3cc85054856546d2a0b9808b5737c6ab293', 'hex'), 'officer.010202', TIMESTAMPTZ '2026-12-10T14:09+07:00', TIMESTAMPTZ '2026-12-10T16:09+07:00', '552390f8-c027-4027-8c3e-340191b560c0.bin'),
    ('TSK-00000008', decode('b44b70128fa56960fd1c6da6be7c05a36a16e89fb6cbf996881494e8cb00ebea9f418cd350bf3a04631b72532b892ca40543bdc7df7e82c5d90472ecbb9d665eeec3f7393cbfded63b0003676f5d2678b39a2f0f7e718bd5fceb56a4ff47cab433d819e1c45e99b91c63e9316685c7b323ea8428d157ec31b1c542ced3a7318a586c296b694c52a2c9545ce1313ee0366c76d61b16d4e094d06b70a7dac606c6222328420bb8ddd705c2d7572b13b0795f9e8ee899f24f248c4495ba1e20db8d56dd90e3056e95e6b359016e7177a9532ad801cf3eaf33a08e5efed7bf7da4d529849118b3b22c0acce47d05ff54d15d4afa0181282db538e94cf38a8bdd6ec5fe74287f9e748407b08a473cc33fb74c1c553acd259cb3ff00abf662269acdff9eaa655a55b8c6f68887ae3a56706d67d5e090cb9f0a89c897deb1e5a293900c69f9695bace04f8db71aa8570e1cf5e54292ff1216955bd17ee18a000923fae118b0dfcdcd854049361f97d6a4fa6944880e9c00a307fec1d6c7f5f7d516f9924b2ee680e108b114af2f9ec36b6a17c4a1812fdd4070bb076169031f24dfc0e77651661527b67fbade64333b674640419cf2167c05275c631335d662b1c36f818a6c097a11bf29c4eed0356b4a7985efdeed6159250ddf322cf8a887948feb2c5a22829824489d1535243d34b426db5dc292aab2ddbfe020c0368fd82e283105039beb966e6255e356452a69c80f13707fdb4555c71105de325901d38e364fd46be05ff68279f784d20e97a5fc59fb4de684c3794e73c154a499b7837e280c2bd402949bc930d3fd8539981bf507ddbd07032218f79339abd2a7440783e0bebe6568e82267949e2a7b61967233e36f83825e7263add6e2a31360f7686c65caa2afe81f4c829bc34558700dee825b343f845f22edeb3ba59da8f3990656b6d3245167ef68cb18875cff0a8e22c57ba141bf8633568a969b5d98ef9bf0d4921391285c0bae44145939530c363363f817fb520cca10ecc047f3f83c985e2a0b1c376d3687b28b41adba40240688eb71224ddf0c0efa08b623e7b5c3ddf08b8b2b8c84b40532a69ac38165a182ac3ba01a8ed6f3138760b0e712ffdf1696ca812679f659a9255e51e1d299a19c4d8bc2aceba6b4c42c925121a95c8561622ac8a6d03e4792c7a477c0aae101ce536d40878f1c268bd688ebe659ac972ea4833c4d82c8d5d77c5b60e525c2d32318aab9f78ebd3e240839443acc6d1cad9eeebf5fa99a3597ea45cd3c959ae23b23c445e72c7cf29f69d4232dde02a386fd09fa88399ca4016e6320d99f', 'hex'), 'officer.220101', TIMESTAMPTZ '2026-12-11T00:09+07:00', TIMESTAMPTZ '2026-12-11T02:09+07:00', '1e4019e6-9ee7-4348-94b9-45ae4583bdfe.bin')
) AS v (task_number, form_encrypted, username, saved_at, submitted_at, file_name)
JOIN tasks t ON t.task_number = v.task_number
JOIN users u ON u.username = v.username
LEFT JOIN images i ON i.file_name = v.file_name;

INSERT INTO submissions (task_id, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, created_at, updated_at)
SELECT t.id, v.target, v.transaction_id, v.payload_encrypted, v.status, v.last_error, v.response_summary, v.sent_at, v.created_at, v.updated_at
FROM (VALUES
    ('TSK-00000006', 'MLVT', 'PONLEU-MLVT-TSK-00000006', decode('544ae112b17c258bbbd87dacc4dc7698fc61c148a3e2f9a2b2b9305dc2ca8e302d00ab94bbd423f8471b142af3580d86288ef33d3a25595796e5d7aa80b8b32c4197c9063e3026faa2c4c5b4aa2912e91fee99f89f87995cde5f676c33ffd63e3b7a8ba84252029abc17b71cae1c888a3b77623595db3733e4c78ba897b84617849dd91f63ae26f5cca367715a22256734d726014df8f9a7b610ac7444db7e6284b03459d3fc58f1c4f8c261e6f41a053bb50054b8aea94765fb16a1c187c945756b904d21f834689252282821c706407df2906760b84190f533b5f383f115c54e0de2fb47dca4a4daa5eb1c078c52bf4fa33371b8404d641338bbe26ba784b466208062a855ac9b71e63a45588388d522674bf82cfb9bec4d98029a4d51a76f5aa77f61a1d81d54fe5e57f37562f39e4633759156d71b61c4b8043cf0ff2331ad3c003989dbf329b7b95dd65c93fb2d75503065e85e6d0345fa19a53d8c88562827f1c354d76c80f82f0ec13480bdc9c4cc1330efea476de8d8dd4317144482b0660766e663f934e07705b6bac247ab8cc3e93ff5379ec498e65ee152d3a49de38131589ad2d13411f4ed8abb8b5912109e4206da8a1aa240eeb9f77dc7fb285ad92d3c37b324e5a6607f913c395166cd830394658da7a41c9e4db16d102a6562c21bc033b3ca9de3ad5a1bf27694387e28123221b673786421ddb6192fd6170066c3fcde346b2ba6ac914afe4ae60983fa648e006f3958612367dead1cd7457b83b927df682dbeb5b63931ef290296dfe797a872b0723c1efe7e2f8fd2887b0329920010678f99a3686e706a77e00af729c76f94234715876a55be86e1b120de4e4531428d3de5df44d408b3e84a1c51f2a7363e0c88998af82d822307ff0a679febe9415f76ff2d14673335e7151b84ee48e69fb5ab3244e3c49b775a6107bd9cb971faa71c5342022c0bec8701b3c2b88bf8662e21b26d51588bccca02c57aeb6da779ab3baeb27e0fb4a23bc99c4b66745aeb41ff37455fdba65ea9315f9625be1cd397597f309ee725543045afedc49421161c9f06d3f0376fb7a4be19e0405f65c9c56ffc50bf6dd3ff68ad233b460bf14face3475e9c633fdcbefca99ffa3037f4947ceb8063fe578c1f176a1454120f0403ce77067d555a05a6797410d2540f', 'hex'), 'SENT', NULL::text, 'UPDATED', TIMESTAMPTZ '2026-12-10T17:09+07:00', TIMESTAMPTZ '2026-12-10T16:09+07:00', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('TSK-00000006', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000006', decode('c2f76d9055bfe27ce6466520460e3de65ae52d7e785821ce38a88e1b7ff4346fd131bbac38cc3c087b60a109c3dc1425aaa6512432f7c96e5c91f8efc2ead2061d42a7af39d2f36503a9ccbc7d349ae9ee2138168d9d1fa564f3222d2c19aa61f6cc28bc2877754f55fd1759547dc8be827f05d554b09a817f9d43c0df7c86310331e5bf8f8931e322d9006f2b6bf3463479da12e9f647d3dffe50b97aa4eb3d1e14843224e8a7abb10c85d7797a55825d1c968fc6aba1a1f137e6cfd2161c9104a216a3e5d812960f1699c5e04288ec4834a25af82f2b604943dfbdb776cee787103b1cc3c6550f90ab08924bafedcd8a56cac2105e8cbf84bc38591835bfd6b171b38032dd148dc259775e93a22461af922e25b45acd5384861126841f5439c6d008a9c75e5c8450f1e9fa4623486a4d76e894d425c559f089bd37909e40bd63630bc226071c53c43366b69cb6159a4f1b452c18d42f3b25c6a9271b1b5ea23c7d263c8caf1fb925ea815466e80fdc284af1b91649133c847b3aec590b3f1560393dea15e04862d8b78ee874ba18a482868336990743ce587e4b509062e6cada5c041cebc9150c809678be7547487db4bedb2a1219db73342b91afdfd799cfd6de10b94b7816c662d0a2922eb3fb0b148c44d4eab5c281b97f1108405ed05bd08d2ac849a86370fd077d2dcd72b26ba5bfbb372e1cd403bfe0d1a56869e5197469808c06c45fb86f3309cefe28eabac4b54251e99f3491906a3a79436c547b95bc55a0c9246a6d783748f8f8bb8fed1ed993c9adeec92ac799dabffd3f2744666f21153b03bc29d4fa30be16fd84c8e56cf3556aa0508cd99c537e29b307ed125e25c7ae69f6b824fb1340eb41985641eb08b1bb83e0316378e76f9e5c58bd6a1c3b60b9368c74093dcf264756a6a1daee1ce308c58e0cc02cb3a623e5cfbb48bdedc0879fd6f247b16a9e35270b4b49b22facb7052837a9180deda9b8886f7bc4e2b6452d3e0d2a5c970988fb0c11c65467cf03de94ea00afd486b331cc15c2765e8be080f8c3469ee7a6136298598db414022287246e569e16f280aa07230712324ad344969a644d12a0ce968cfb2546fa33f60674c0ae11acc1e57b219e66a246551ad3f2b4b307d81f27be552eab7b3c2fb2495523910c54e23613312ac5fdc653fa868ce2cfb238cb8da85c22746387b95672f645973d547f377bf63558ea664a81492b0db02cfea38d3ed2baf1f434c00800a6e161db58f43231b0dc5f9a90cc9fba4c72db0d3a9c0f6ba0319ddf3cf51a56391ea26fa6c1e904e12fcf669346e8c596e7f2d3cbf69de5fc43123c6f626847cdd10f545cd8dcf15f6dd990dd4ab78486bdf34a4ef6cefc9ff0b47028dcca0bfe531d12bd8ed7640d15b9c054d17320dea108e1af8f1d59c4b5c5a8e341526fc0e315ec3325f063342e61274a10198d391bb1e03782994fa92492b0874c3bf45ab0670405d547c105f2ec053b993e7b41e8174f09e01ff4d84d041fcc3d128c69e0011253044ebc2bb49f01a42af5fc06f8484046a72203e794e7a21700e347ca828ac5107ec20059d3c290fca258549043ba47f62e31802c3877c7332ee9f901c3e1535d8957ce95cb1f9134cf76066473c5fc1d185850d421ba0e77f37b068129a0614d0726a69276234f4917a0125393437ad9fee5df70c9d6b9d0099b11a436892e900680189d672fb45177f72a7ea534ff132754bc7af40d4984a93d0d2fdbfebc3a9915903dae2fad53e44af844b6f169c53d24da739d653494e292b12cd1931bbb', 'hex'), 'SENT', NULL::text, 'UPDATED HH-010202-0001', TIMESTAMPTZ '2026-12-10T17:09+07:00', TIMESTAMPTZ '2026-12-10T16:09+07:00', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('TSK-00000008', 'MLVT', 'PONLEU-MLVT-TSK-00000008', decode('53687e628c8c4ec866915d2aeb4f69519d4e588b3caa81833ce96c932d26b29bc1eaceeb3cf364df51cebac45e11b1cf8aa697dda5e6053f2b38d65f1305e66a8a3d35a66d0ecb8545b6b2d7680889b8adf6f898a0eefe804824fb6177c9e1aaf72be203946c8e8289f09a49181f747c284f2db72fc0a99f6ee0430f7460ae1b5d10b52bc87c4c6bf6feb37eaf2a896ce8302ea72ffa4aa362c0f4abe05c511c0a08da2f1b3d4c77b4b61e190bae11c2b891f8c0097033bd291cc9b4ada643b66843bcd7a72994b07fd58ff42ae3337660b3a52ff0ccc6f567648f680ac88f4d65c01a7320fcd42a7e7784d9a08ad14f4cf3c4cf9f05c5858ac8e16fdb79b6a53efee0fa14a8fc38761502f79fa3e0ae110d6561f3be6aa3f63774fbe631d0d24bcb5e44eb1d691fe1c15dbad24648891d99c87a2e9193e26a93740a30ecca18757f5c75e06ba310c8c6b27d6b7fefb971b0847682f7bd6f400f53093a7b8d042dde1b40a85b92dde48c8b873af05330ace2e005f4ab92957bb964d780b0c2d83202749d385586ea2a7a241d7f1659c2a2cba9c9b50c3a1a54613e4bf140259f503c42175d36984473f0122b0680143ba9f51d7d17bf1ebc005e5a3c108947ac7a62abcf948c5548b4d61e3e9c1f0fd5805187e6a6cf07e022dded6fe1f88cda5109792a3e5733d693b357ce67b1af9fc8f0511584fb1820b2679112d2ef3a165522d90df066584674377eb400460264e848aa61c48bf91b8e9e80290c60d9b96f8434f2cfffda58d651bbfc5898357f0a5cc3c9b873d04012527e6eaee2d30642791747c889308d548aedfbab59bcef1c8939b0f4cbfe868c943fd29f2453152f30d9165d4d77efbbb3aab98a96847587dabfd68b287602efb68352540fcffc959657f8a0ab2b0fdcad75e2ac6bb7010716b9be4c5b458851a42b6a5c4037f459da6cc804f052890e052f4733a5e0cea087bb0669ce28a939e59d2fcb2cc1eb1528fdf0b33422602c4a71cda027388a', 'hex'), 'SENT', NULL::text, 'UPDATED', TIMESTAMPTZ '2026-12-11T03:09+07:00', TIMESTAMPTZ '2026-12-11T02:09+07:00', TIMESTAMPTZ '2026-12-11T03:09+07:00'),
    ('TSK-00000008', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000008', decode('1932a33c3f8071eec3dd7eee116625d050c9ee3fdb422ebfcaa704d6ebb433bd1ea4b4646515b7c01797b2b23e16a041b9927621cbe299eb18592b06c34be233038df3fc0fad79ce58894d4bf74995f33c1a9a63d2777dad0765827a4ca20b64842c3ace536c591255487675cce77a98da8f7034379943efdbd47d849b9589122349f52ee8bb2202513d361a322ee1ac3ee82b75a22f5e27d8892b34b79bce3db18e3f470b2a7ea6eae76861038991a66f0a3e14fb4a4768037387ecb04f4561180c64dce568ecb61e33d80cb952298fd7ef9d901a834e7c464ac79fd8af1326f62edcc7fd8bfcb506a2029a5a21e0aad6b02d2c5cafa37cb085aa2d842922b82a37a656aab997e0cbfd5361341d1b5d9c4654fa860f3e05180d215842ed685c9dee2b583e0ade9a438b5e6e19a1301b7ddebe8735c06a06a31a75368f211b4b30b91140f9943d8e09bde6cefcdb960b421709233f0a5115e101fdcb86f1be0b5c035519299ab63ec572062ab010dd3d071986cab84a1bef11b875c2abcd9b3432054b807be76bf301986610481871b4310f45706ecef773113776551272134be23405e6e1c0a1f3d9821acbca4d6269ddc5ff2981d4acbf56f3cd471ec8993212a954c968373ff879c5c790dd40d609199957e7544d95b689384a36aa4b25f7dc7ee249f3c5225ef9b90b1706b2d78c070a7ce07f94fc8af6e7951b50d32cc255416d875db88246b54894f56b839f374d7f2726127809515b67ad3f84c8deb4dc95bec4b8d1d593425a098399838f651c5badf4135601bf54200face7d4119ef687fd7cafb92b002dcb4a958686111394c321e43eb01b10efb8aa031a4e7c2d804f776426282447949de1592acbacab6ac88dd87fccbfcc4934242f6afc120e4dea6e8e2ce2b0a4b8aab65d1e553ee388b202c3200be60a870fece33cfa15f549c755e5355d90b88c36ea31a7b2c3aeea60d7c6698d7bc7ed05aefab9909bee02b7762fa259b522ca910e8ac381a78c5cc739560424ec5c4f63749ad029166ed48cd28b65a9a47e0e56dd5d8e0c41f9acaaab0b01c1b0a16f9c9881e05baf44e9af1da6e2fa00f3a0ae9b2bee48e938d03f41e08b314d31c5aa9702b9d9b417f611261d49363396c46de859a40b03a325ed595c408bd4257d6a2eb08486a944af543061662d63aa9aad87b9940e0578fe428ccc4229869067cb08aa08484524b567f1c060135c1563e5e4ccdabcbba29c47deb67b2d71b630a7a2decdb555f89d070ea7452fbe34fc697e7f407937319b8540c81dcd1cc359faf7652112515ea06927869b60fcadd3b84c12c8f5f2ee38666e9d128d28af8ab4082c65915a3be2669925b9ed7445132fa6a401201aad0be964b1f961cd355686f04fd06d6757f7eecc631e', 'hex'), 'FAILED', 'ServiceUnavailable: 503 Service Unavailable: "{"result":"UNAVAILABLE"}"', NULL::text, NULL::timestamptz, TIMESTAMPTZ '2026-12-11T02:09+07:00', TIMESTAMPTZ '2026-12-11T04:09+07:00')
) AS v (task_number, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, created_at, updated_at)
JOIN tasks t ON t.task_number = v.task_number;

INSERT INTO exchange_logs (direction, data_source_id, transaction_id, record_reference, field_names, outcome, created_at)
SELECT v.direction, ds.id, v.transaction_id, v.record_reference, v.field_names, v.outcome, v.created_at
FROM (VALUES
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-010201-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-010201-0002', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-020101-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-170101-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-010202-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-220101-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T04:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-001', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-002', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-003', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-004', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-005', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-11-04T10:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-007', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-008', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-009', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-010', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-011', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-012', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-013', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-014', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-015', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-11-25T06:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-016', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-BAD', 'recordId,fullNameEn,sex,updatedAt', 'REJECTED', TIMESTAMPTZ '2026-12-03T14:09+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'DUPLICATE', TIMESTAMPTZ '2026-12-09T10:09+07:00'),
    ('OUTBOUND', 'MLVT', 'PONLEU-MLVT-TSK-00000006', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,skills[].code,skills[].yearsExperience,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('OUTBOUND', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000006', 'HH-010202-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('OUTBOUND', 'MLVT', 'PONLEU-MLVT-TSK-00000008', 'MOCK-RET-008', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,skills[].code,skills[].yearsExperience,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-11T03:09+07:00'),
    ('OUTBOUND', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000008', 'HH-220101-0001', 'householdId,registrationStatus,registrationUnit,assessment.status,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'FAILED', TIMESTAMPTZ '2026-12-11T04:09+07:00')
) AS v (direction, source, transaction_id, record_reference, field_names, outcome, created_at)
JOIN data_sources ds ON ds.code = v.source
ORDER BY v.created_at;

INSERT INTO processing_jobs (job_type, mlvt_returnee_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)
SELECT 'MATCH_RETURNEE', r.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at
FROM (VALUES
    ('MOCK-RET-001', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-002', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-003', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-004', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-005', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-11-04T10:09+07:00', TIMESTAMPTZ '2026-11-04T10:10+07:00'),
    ('MOCK-RET-006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-007', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-008', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-009', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-010', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-011', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-012', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-03T14:09+07:00', TIMESTAMPTZ '2026-12-03T14:10+07:00'),
    ('MOCK-RET-013', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-09T10:09+07:00', TIMESTAMPTZ '2026-12-09T10:10+07:00'),
    ('MOCK-RET-014', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-09T10:09+07:00', TIMESTAMPTZ '2026-12-09T10:10+07:00'),
    ('MOCK-RET-015', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-11-25T06:09+07:00', TIMESTAMPTZ '2026-11-25T06:10+07:00'),
    ('MOCK-RET-016', 'FAILED', 4, 'Household lookup timed out after 10000 ms', TIMESTAMPTZ '2026-12-09T10:09+07:00', TIMESTAMPTZ '2026-12-09T10:13+07:00')
) AS v (record_id, status, attempts, last_error, created_at, completed_at)
JOIN mlvt_returnees r ON r.record_id = v.record_id;

INSERT INTO processing_jobs (job_type, submission_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)
SELECT 'SEND_SUBMISSION', s.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at
FROM (VALUES
    ('PONLEU-MLVT-TSK-00000006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-10T16:09+07:00', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('PONLEU-IDPOOR-TSK-00000006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-10T16:09+07:00', TIMESTAMPTZ '2026-12-10T17:09+07:00'),
    ('PONLEU-MLVT-TSK-00000008', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-11T02:09+07:00', TIMESTAMPTZ '2026-12-11T03:09+07:00'),
    ('PONLEU-IDPOOR-TSK-00000008', 'FAILED', 4, 'ServiceUnavailable: 503 Service Unavailable: "{"result":"UNAVAILABLE"}"', TIMESTAMPTZ '2026-12-11T02:09+07:00', TIMESTAMPTZ '2026-12-11T04:09+07:00')
) AS v (transaction_id, status, attempts, last_error, created_at, completed_at)
JOIN submissions s ON s.transaction_id = v.transaction_id;

SELECT setval('task_number_seq', 12);

COMMIT;

SELECT 'users' AS table_name, count(*) AS rows FROM users
UNION ALL SELECT 'officer_communes', count(*) FROM officer_communes
UNION ALL SELECT 'camdx_transactions', count(*) FROM camdx_transactions
UNION ALL SELECT 'idpoor_households', count(*) FROM idpoor_households
UNION ALL SELECT 'idpoor_household_members', count(*) FROM idpoor_household_members
UNION ALL SELECT 'mlvt_returnees', count(*) FROM mlvt_returnees
UNION ALL SELECT 'images', count(*) FROM images
UNION ALL SELECT 'person_documents', count(*) FROM person_documents
UNION ALL SELECT 'tasks', count(*) FROM tasks
UNION ALL SELECT 'task_returnees', count(*) FROM task_returnees
UNION ALL SELECT 'task_activities', count(*) FROM task_activities
UNION ALL SELECT 'task_visits', count(*) FROM task_visits
UNION ALL SELECT 'submissions', count(*) FROM submissions
UNION ALL SELECT 'exchange_logs', count(*) FROM exchange_logs
UNION ALL SELECT 'processing_jobs', count(*) FROM processing_jobs;
