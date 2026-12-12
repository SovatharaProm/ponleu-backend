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

INSERT INTO users (username, password_hash, has_temporary_password, full_name, email, role, is_active, created_by_id, created_at, suspended_at, suspended_by_id, suspension_reason)
SELECT v.username, '$2a$10$Vwq2MNlvIC3NcPRaaDJTyem7ne9KtcoQ9zkiswYGUYZtH36YP0jyC', v.temporary_password, v.full_name, v.email, v.role, v.active, mock_admin.id, v.created_at, v.suspended_at, CASE WHEN v.suspended_at IS NULL THEN NULL ELSE mock_admin.id END, v.suspension_reason
FROM (VALUES
    ('admin.demo', 'Demo Admin', 'admin.demo@example.com', 'ADMIN', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1201', 'Officer Chamkar Mon', 'officer.1201@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1202', 'Officer Doun Penh', 'officer.1202@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1203', 'Officer Prampir Meakkakra', 'officer.1203@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1204', 'Officer Tuol Kouk', 'officer.1204@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1206', 'Officer Mean Chey', 'officer.1206@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1208', 'Officer Saen Sokh', 'officer.1208@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1213', 'Officer Boeng Keng Kang', 'officer.1213@example.com', 'OFFICER', true, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text),
    ('officer.1208.old', 'Former Officer Saen Sokh', 'officer.1208.old@example.com', 'OFFICER', false, false, TIMESTAMPTZ '2026-11-22T15:00+07:00', TIMESTAMPTZ '2026-12-09T15:00+07:00', 'Handed over to Officer Saen Sokh'),
    ('officer.1206.new', 'New Officer Mean Chey', 'officer.1206.new@example.com', 'OFFICER', true, true, TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz, NULL::text)
) AS v (username, full_name, email, role, active, temporary_password, created_at, suspended_at, suspension_reason)
CROSS JOIN mock_admin
ON CONFLICT (username) DO NOTHING;

INSERT INTO officer_communes (officer_id, commune_code, assigned_by_id, assigned_at, revoked_at, revoked_by_id)
SELECT u.id, v.commune_code, mock_admin.id, v.assigned_at, v.revoked_at, CASE WHEN v.revoked_at IS NULL THEN NULL ELSE mock_admin.id END
FROM (VALUES
    ('officer.1201', '120101', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1201', '120110', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1202', '120208', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1202', '120211', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1203', '120306', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1203', '120307', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1204', '120404', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1204', '120407', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1206', '120608', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1206', '120609', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1206', '120610', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1206', '120611', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1206', '120612', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1208', '120801', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1208', '120802', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1213', '121301', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1213', '121302', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz),
    ('officer.1208.old', '120801', TIMESTAMPTZ '2026-11-22T15:00+07:00', TIMESTAMPTZ '2026-12-09T15:00+07:00'),
    ('officer.1206.new', '120608', TIMESTAMPTZ '2026-11-22T15:00+07:00', NULL::timestamptz)
) AS v (username, commune_code, assigned_at, revoked_at)
JOIN users u ON u.username = v.username
CROSS JOIN mock_admin
ON CONFLICT (officer_id, commune_code) DO NOTHING;

INSERT INTO camdx_transactions (id, data_source_id, received_count, accepted_count, duplicate_count, rejected_count, received_at)
SELECT v.id, ds.id, v.received, v.accepted, v.duplicates, v.rejected, v.received_at
FROM (VALUES
    ('MOCK-IDPOOR-0001', 'IDPOOR', 6, 6, 0, 0, TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('MOCK-MLVT-0001', 'MLVT', 13, 12, 0, 1, TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-MLVT-0002', 'MLVT', 5, 4, 1, 0, TIMESTAMPTZ '2026-12-10T03:00+07:00')
) AS v (id, source, received, accepted, duplicates, rejected, received_at)
JOIN data_sources ds ON ds.code = v.source;

INSERT INTO idpoor_households (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, card_expires_on, assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, commune_code, content_hash, source_updated_at, created_at, updated_at)
SELECT v.*, v.source_updated_at, v.source_updated_at
FROM (VALUES
    ('HH-120802-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'POOR_1', DATE '2027-10-08', 'COMPLETED', DATE '2025-10-18', '12', '1208', '120802', '12080201', '120802', 'mock-HH-120802-0001', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('HH-120802-0002', 'MOCK-IDPOOR-0001', 'NOT_REGISTERED', 'HOUSEHOLD', NULL::text, NULL::text, NULL::date, 'NOT_ASSESSED', NULL::date, '12', '1208', '120802', '12080201', '120802', 'mock-HH-120802-0002', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('HH-120608-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'EXPIRED', 'POOR_2', DATE '2026-10-13', 'COMPLETED', DATE '2024-10-03', '12', '1206', '120608', '12060801', '120608', 'mock-HH-120608-0001', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('HH-121302-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'AT_RISK', DATE '2028-04-25', 'IN_PROGRESS', DATE '2026-11-12', '12', '1213', '121302', '12130201', '121302', 'mock-HH-121302-0001', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('HH-120801-0001', 'MOCK-IDPOOR-0001', 'REGISTERED', 'HOUSEHOLD', 'ACTIVE', 'POOR_2', DATE '2027-04-11', 'COMPLETED', DATE '2025-01-11', '12', '1208', '120801', '12080101', '120801', 'mock-HH-120801-0001', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('HH-120307-0001', 'MOCK-IDPOOR-0001', 'NOT_REGISTERED', 'HOUSEHOLD', NULL::text, NULL::text, NULL::date, 'NOT_ASSESSED', NULL::date, '12', '1203', '120307', '12030701', '120307', 'mock-HH-120307-0001', TIMESTAMPTZ '2026-12-03T21:00+07:00')
) AS v (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, card_expires_on, assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, commune_code, content_hash, source_updated_at);

INSERT INTO idpoor_household_members (idpoor_household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)
SELECT h.id, v.position, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, v.full_name_en_encrypted, v.sex, v.date_of_birth_encrypted, v.relationship_to_head, v.marital_status, v.disability, v.vital_status
FROM (VALUES
    ('HH-120802-0001', 1, '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('333ee0951b2f3ef07c2981653e55d6b9f3188b6bd03ffa8f1856c8fcd710c53d0565851d0d06956d', 'hex'), decode('55b6263b4983a2f4395d90d919d76c7e32d193ec6332a3268fddc4164d3c0fe9f95537b4c0ad69de90d6c112c77a48974ff8', 'hex'), decode('ab0826c859723b94ea18ca0bd00f7230d0634373062d215b0b60f219ad0f08cfb8164500', 'hex'), 'M', decode('93996e9eefe23d3aa48cfa0072750eec8c1c46f3008a73776f32c00ada24eafca54fa393d34f', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-120802-0001', 2, '449d1e911b8c0b34280cc85f78bf50511cb19b9978adf4d016cdabf752786e62', decode('cf389e8066636a8a3ed1010662513c430e773fe1645bf9dab5ea5a140a6b5bd9ee59ea7633d9dbbb', 'hex'), decode('4a5ff13d2cda172d8586c2f36de19b8e3d2f8263176feeeebb1dec826927d81922b1f7e00a0d521ebe4700fe73eb017626ec', 'hex'), decode('254bf843b5878b02c9a2c2c1ae3e36eb7f06ca667dcb66f9ae7c6d2f41ec855c31af2d24a225', 'hex'), 'F', decode('883980e614c32f2136edf88302bff1b097cb78383204a42caf648208f29c1881316317be1a17', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-120802-0001', 3, NULL::text, NULL::bytea, decode('4266708e42d0035eab3d4915c9894596e8f1f580181b6ec745764da099eb8c82dad4e61b78b6ade353ad89640795c6193aa911bea8b0304e3e4556', 'hex'), decode('424accbf22cb4c70d6515be23196604a8d13ded07e54fb89548924a569d3bff42dd8232d5b41', 'hex'), 'M', decode('011f2ec64271953fcf885162e257de12ee038128ed2198307def0b790f6cf7481aeb5abb73de', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-120802-0001', 4, NULL::text, NULL::bytea, decode('fa63fa5a02eeb937a5166778c990768a22f1b89f14e70f03049f5005d4f12205cba9f7b0b696948f5ab4b60a2aa057f8e713adb2257aa7876339afe03868', 'hex'), decode('b1e386940e113b2f05eac902df1a2ea78925176888c635edfff5d7fff3e9d9cbf2d01f8661970549', 'hex'), 'F', decode('15a833b297c568b3878919410a3911228daa5e6f5fc6d860781caa8041a16f235af1abaa1ad7', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-120802-0002', 1, 'fc590034a51d53e8ec23e115b5b08b6cf21c9694a14dcc0e6d8fa25f323a4dad', decode('17c37c126e04b2fc0ddc62ca7639549a176c2ab75e68b5a5a381b751efc3f6624a70ffeef48bdd7d', 'hex'), decode('6600061e8b247c8ab3b68fe469c7161870eaf23b45b1c4b329e61a4a22ea11ddc4b4590bacf1ed264bf3e3228eb8a6185dc3232388', 'hex'), decode('5c36b061713938afcc959bf42abad135ac8c7cf011d95d0d7bd632b290c1bc6906fb7f8f5fb7', 'hex'), 'F', decode('0b9533b433a278e9dd7f725c576d689ffa09de2a09a6f2d51f4e9419ebdc166f8165cceaf819', 'hex'), 'HEAD', 'WIDOWED', 'NONE', 'ALIVE'),
    ('HH-120802-0002', 2, '022abebb2df4ba05478a44e19fa3a6d9e95f91b7ae40dd6d36c5e0265bc12e45', decode('90e7040f63cf9256639fdb06c7e75bc9c13456895e01ba1b8fe04e4920af55495586b0e347c1dd22', 'hex'), decode('3ad758332e2f7f8ebdb1d042beb1b62934b79a9fb4f9da2a21ca36e397f562cd4f69400558cd4200642ae3d321004369de9bb8f9313673db297831fcdfab', 'hex'), decode('9e16970dfa4dd63c36abe877660a7b42725271790f98aa1e9fc0f774fa09bba331d3e3a228edc7e8c1c7', 'hex'), 'F', decode('c99b1141a3897d89d9151686aba9c3dd6110ea2258adef4156b860495d50f26ee9f06cab1380', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-120802-0002', 3, NULL::text, NULL::bytea, decode('20ed60e68986d79e11030d8976e5d0674fa99c183bd284a9e8d4549b4692a962919dc020b4f5900005ba3a17e8c0285983376333a55df592', 'hex'), decode('d9310e580cb14694c29b3b071be1e22bebd3148fc3f3df4ec7f8285ae5d9f9fbd681ea1abaac', 'hex'), 'M', decode('1d420d8ced5f3ecaa41bd165ac2be4a6220dfe5b5119fb930441254acb34b38bade45000c524', 'hex'), 'CHILD', 'SINGLE', 'SEVERE', 'ALIVE'),
    ('HH-120608-0001', 1, 'ddf1a6ed7ab2baaa236e18bd957e6fcfa6847f1e6a4efaaace9aa73e00f1506c', decode('015d25f82e75202ca4a08df0078e253cfca4e808cb0a4bd73facfa116a9f005a7bde528fcaf93c87', 'hex'), decode('bf56b80c5076352e500ebd439a44aea8d8da6cd4eb0ed82cbc6c9cea193f6bd675a86983af06934d34a17f778f51774b22bbe29142', 'hex'), decode('4265cea33cc645f516f01b216ef5a1209de7ac8cd611436878bc38e62866201d680ca08a65', 'hex'), 'M', decode('de411d9494abe067c7cf54ad8227b474ab2fef7d432b00030cafaca3c002eed24e39ec4a09c9', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-120608-0001', 2, NULL::text, NULL::bytea, decode('ea59eda9596051776a7124bf7e5413b6c8e5b816698eb59f3335bdc11ed231932200f019aa944773b5ad2c26a31b99f9450a', 'hex'), decode('98ec6302f7ef99e375b4d023173a4f5a0fdcffc3181f3d39b4ece1f89511f53e67676e959400', 'hex'), 'F', decode('7cf730d8ac50b10559520bb831838b52aadd7dc826b805486497cea7b7ffa26d4770790ad579', 'hex'), 'SPOUSE', 'MARRIED', 'MODERATE', 'ALIVE'),
    ('HH-121302-0001', 1, '689313bf71bb4459327e620042a6e79f5a47a3ac80846caf411738cd6fbf7f05', decode('cdee11a529d92fa23320eede84957af8dc013b1f5df73476c98868d6a27301b5d5fe2212f85c6091', 'hex'), decode('a0df902fea55a2245181c1bf180449b95526b9b10ffb0702867a13a8f135483c2cdf93f0ff16a815ad05e18ae2e25a07d1c18b80db014f4443e0fc5a5092', 'hex'), decode('b44a796279e767df1e6431bd043693a473d0e78f796711c62999a78eb81947d4aebac3c4d4277ed58d', 'hex'), 'M', decode('cdb7c03dc311e404588c765220912ed27d9a82e7f0d6d2bc36025c7b1c2dd6821dea6221b198', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-121302-0001', 2, NULL::text, NULL::bytea, decode('d9a335cbf1ed921ffa6b9362a6989e7915ff37550263730ec4ebbc69104642375835d2591b60980bc4801c50c37de15e297b6c6af08df00909dabd051100', 'hex'), decode('e5160fd0fb4bc05c32e45ca6cf2b718fae5b8f5a5ef4775b602dba39df67940b79a92db9bb988d', 'hex'), 'F', decode('c24e014baa668e06d948a82c52acd05528ecbcbf1207c294fa55aceb95df6b3bc9ad121daec4', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-120801-0001', 1, '75e1ed331caa76474777ded3b1fd85bc4b5b68cdac642fe39c3aab0ff03ea1d4', decode('168eeb97c22e67f550eaeb9754ecbfb3601fafde7c611229499314846ed67f92da63389251915b2c', 'hex'), decode('086fc49293c4357bc945c0a5857875d739cb81071bed5a9ade976af851036afdb3d079614803bcede7db7ac8c4a62bd821b6', 'hex'), decode('d8cd58bc6092f372822e6c4586f7c2e2ff6506bef4421893a7a10b57947a70ad1503765b4c2b', 'hex'), 'F', decode('d02e5fd18c206aa1c318d57884148a8f26bba61ff59c0cb3238341d6c16910718fc440df1897', 'hex'), 'HEAD', 'DIVORCED', 'NONE', 'ALIVE'),
    ('HH-120801-0001', 2, NULL::text, NULL::bytea, decode('98e45eca08ad095862a512f39053b3f3acd4d34f0db62e0e328d12b3e6ace1a8fbc66df7bc4f988487d9b59045cb5d63e083', 'hex'), decode('1192d9497fa41ddf0b240fc76db819f2d49ab8fa2ccf95aa132f80b77320b11465bca745a79b4cc5', 'hex'), 'F', decode('9b95071422a25a2076474ece2b3f73503bb3b50a05a8d1f36cfcb92939aaf50705343dff3387', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-120801-0001', 3, NULL::text, NULL::bytea, decode('d4736c1f3baad69dc8b3d84f490d363caf632f88dd7fa9ce1fceff9a71908c9918a24f08c748b82d41300972debe46ab8ea60bfab2', 'hex'), decode('7174f02da61885135b91796314a67d024bf2d4c886a8591da0c6aa6f626065401c2b7ff8d80d5508', 'hex'), 'M', decode('5728cdd48f9d6f11b8476e640ac5dc0f7c695fbc2ef75c44a0772b1fef50805a290b56f624f3', 'hex'), 'CHILD', 'SINGLE', 'NONE', 'ALIVE'),
    ('HH-120307-0001', 1, '7555cedaad8b787ade4b59891e4d31936f7efc3504cea5d0b0c2005783ddb24c', decode('ee3d5b04913218f914a4a7ab007a75af0c74468b679c55c7c7123a8b1c7fe627da0098e4af5e271e', 'hex'), decode('458ad9effbeb3019d72343570e2b289bba055fc7bb07ee55e49d0c01b5e9732c33d6d83cbbb899b25ac10bd95d2b47faf8dece53a5', 'hex'), decode('b31330bf7d276365777a3ca94365a2f82677b1df4128adb367b331411250cee3ea06968433', 'hex'), 'M', decode('9a177b9bf5b1fa1f13a3e516d4783135b915052a1fe375631d2af340708cc0a656e1750552f8', 'hex'), 'HEAD', 'MARRIED', 'NONE', 'ALIVE'),
    ('HH-120307-0001', 2, NULL::text, NULL::bytea, decode('2cc6d35048c0bb06effefb476ea2087cafecb998c6de7fdc3e32936c9bf76c8fe545344dcab767f31ebd035d50e7c35ac251', 'hex'), decode('c4d1177cf121f07b8da61536380f0f5d8c44a171acac45ed4af1eab799c3b74c053399a58f292b', 'hex'), 'F', decode('d9f73959d324a63efc5f6b910187d7070efd2f26897d3548de6b44a00d1fa0db0ba91bc6d039', 'hex'), 'SPOUSE', 'MARRIED', 'NONE', 'ALIVE')
) AS v (household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)
JOIN idpoor_households h ON h.household_id = v.household_id;

INSERT INTO mlvt_returnees (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, village_id, content_hash, source_updated_at, created_at, updated_at)
SELECT v.record_id, v.camdx_transaction_id, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, v.full_name_en_encrypted, v.sex, v.date_of_birth_encrypted, v.phone_encrypted, v.return_date, v.return_from, v.return_reason, v.employment_status, v.reported_province_code, v.reported_district_code, v.reported_commune_code, v.reported_village_code, v.address_line1_encrypted, v.commune_code, (SELECT vl.id FROM villages vl WHERE vl.commune_code = v.commune_code AND vl.code = v.reported_village_code ORDER BY vl.id LIMIT 1), v.content_hash, v.received_at, v.received_at, v.received_at
FROM (VALUES
    ('MOCK-RET-001', 'MOCK-MLVT-0001', '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('b1c72fcf354a8cb99b91d4623e93367105ea73831db3ded83663b86363788af2f30030ef46b820e8', 'hex'), decode('9ca2572a651d30cbafe52c3a27752499363f4304e64bc7ad45b2652f501fdba515c253e28aa0d46e5f1bc0ccba52f062f794', 'hex'), decode('f51f1b187edc1e2418c559aa5278722e1970877abf5e8cbd02eb8b5a733845be68dca5ef', 'hex'), 'M', decode('b7247f81f044e69bba3733558b05c288c75ef722d17cef71916cc57f6dbfa0a1194ebfba8c45', 'hex'), decode('03d27f480820d36c6555f3b0c4e564fe21e56fa16ce90d020e24ebb1fbd7784cd39cf5fbd7', 'hex'), DATE '2026-12-03', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '12', '1208', '120802', '12080201', decode('1d3d6d54c639f9f13ed7608e6da55e4f9a1a98a6aef0403fbedba1c98577b0b7084205761d88885ed10e927ebbf160890c7f', 'hex'), '120802', 'mock-MOCK-RET-001', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-002', 'MOCK-MLVT-0001', '022abebb2df4ba05478a44e19fa3a6d9e95f91b7ae40dd6d36c5e0265bc12e45', decode('80a053ea14a036a8c675c784c78327852b97350fd8ded4587225dc00aed4f7814d6d876951beb7d3', 'hex'), decode('246830b263b8219f7aa8a9a09c8682916bb2f8dd03cbed1920950bb12e32267cfc3a63759d44d2c3a9f29cc281f290af737678e5c5d7eacaf34b03f442fc', 'hex'), decode('9cc677127d3c7e0d60bb0dd3fde688927a4b9b4fdacd9e7d666f575870be3ba5299cad375f5ba0dcd059', 'hex'), 'F', decode('34d59447bcb67c2c9079ecde95099addf79a6a2b31b0d46abcec5de0a81716857c379bed54de', 'hex'), decode('58eb092481afdb081f1a7dbe233f43afe8ee6224c176c9b8c80e6c26425135a1e60bd1625d', 'hex'), DATE '2026-12-03', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '12', '1208', '120802', '12080201', decode('7ffcb853d0285789cdd0b283960386bc400daae09c490b04d7202bb0789c3e331f61bb6b08ce24cbb5ca6584b0', 'hex'), '120802', 'mock-MOCK-RET-002', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-003', 'MOCK-MLVT-0001', 'e81eb6242dffd73aefd0f5e5cd593027ba1165d5d503c4fb42309f7eb7a5f66d', decode('35d6fd18ed8b0bef2644a70a671639ad9b63a54db05bf2f9f37225544769da0070990b3c93fc3154', 'hex'), decode('3080c272a0fb83c9c0d96adef2e195984bc29d29cb263baaca71ca2bc046fc8a8436d7813277f37bc17013c38fd631051481', 'hex'), decode('6258d38882c6a395249dd81a53812a1baf2800fe892efe47fccbfff59f72539310e1c9f4d0', 'hex'), 'F', decode('8fade52acb379c5e29365d2ca5f2e463f7d803921b7418669def6cb710a4fcfd34bce7f340f5', 'hex'), decode('31c4378bc1d0398360a2ce4847d26c959dd35899ea8f90338b47d5c90e216197577fe057ed', 'hex'), DATE '2026-12-02', 'MY', 'CONTRACT_ENDED', 'UNEMPLOYED', '12', '1208', '120802', '12080201', decode('d6bdef6c0f3842ae3405b63839fece809d3840abc772a3194eb0f73a5a366f7faa827444e2a1dc4a636bdd2d9978e51129ae7367b2', 'hex'), '120802', 'mock-MOCK-RET-003', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-004', 'MOCK-MLVT-0001', 'ddf1a6ed7ab2baaa236e18bd957e6fcfa6847f1e6a4efaaace9aa73e00f1506c', decode('6d8d425a4488008f6af700e017ad784c87019bafd3a7ef281f911371af736c44b6c59495695f47ba', 'hex'), decode('1320aaf6eefb5c94e504aedd6e8ebefb57319a7d8b7e7978ed4098ece56b3f088e6288fdcf5eb03f4aafe3bb140eea557f5d2c2346', 'hex'), decode('4e9539f9ffb38b167e9489dbd6ab8c5e87881449334b9e63c2f0254141bd6705e2e845016f0f', 'hex'), 'M', decode('9ff0593186c52b5019fda354da94ba7348e5993be549effda18fca434cca89e5ae106d347fe7', 'hex'), decode('9d7009631b9e124a2f870a23ad323df0150fee3e7bc5056200309c6ebdb6c091282f52ea4b', 'hex'), DATE '2026-12-01', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '12', '1206', '120608', '12060801', decode('c5f75cdf21c240f74e18364d9e3878ab1242b4c3c2e40c65240c86f191834fb21ad67f4fe712e600fc7e', 'hex'), '120608', 'mock-MOCK-RET-004', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-005', 'MOCK-MLVT-0001', 'f5624047f9cd61fdc3d04c8f7ed3aa174f13847cf9f5aedab1572bba464503c5', decode('1faffdd04f1afe28fccd36d8525fe0e41423e5b8a81a9fc4b4ed1c59af7ea219cc75aadda9d4b9cc', 'hex'), decode('1b7e9e43a5e151f96ace81429ccbfd1659dad3ce22ea7e231aa43e5b0245cffcf7442af43d5c8271fdb4d6573efdff345afc', 'hex'), decode('4b19fb38f212fa0a6a9c91ebce7ffa1db337f5d115d9c1c8533a93fa2fc43c576cc2a532a17c05', 'hex'), 'M', decode('69b7e19b616f09385893c3e7fe665b076e45fd935af9cab9ea5205a50629bcaf54015c3db72a', 'hex'), decode('e818c9cbe4205d25d806b85549da6858fc698172eb73d7e6d6a5c4a971e10da349d45a23ef', 'hex'), DATE '2026-11-02', 'KR', 'DEPORTED', 'UNEMPLOYED', '12', '1206', '120611', '12061101', decode('824a89a08e3b87f5c65ad1e3b877a78738e21e67d6a458d8c1e1bdf150b685dd34fd354c4dba5aa9927913cf9c61e893004c', 'hex'), '120611', 'mock-MOCK-RET-005', TIMESTAMPTZ '2026-11-05T03:00+07:00'),
    ('MOCK-RET-006', 'MOCK-MLVT-0001', '75e1ed331caa76474777ded3b1fd85bc4b5b68cdac642fe39c3aab0ff03ea1d4', decode('925e0965c46751369a2aa0c251f435fee14bc096f2a9cacb0fe0474019da4f0ec20f019808235a7f', 'hex'), decode('6c8734865c3ea18b3fe71f12ae8d5825081ac739a72f3a40c35c95d77278e0d8ba93ed962cb45745a55019d37dce6f0ca3c7', 'hex'), decode('21ec233b7003411b7c0dac832aa600232ac70b8224becedb89617c74e3afc705d21bb7f897b5', 'hex'), 'F', decode('eb89376263e32fa0b3d267b3c5a2c0a50b388f1d01ddbec04f23c1d9288d3081083ff1cfd1d9', 'hex'), decode('9d827a365377074c19abef440535417f85498ee9759340a5d82def60d4b68c051b819d36ff', 'hex'), DATE '2026-11-30', 'TH', 'FAMILY_REASONS', 'UNEMPLOYED', '12', '1208', '120801', '12080101', decode('9ccd6c1eff355b7d900081e012030acc34da2c012f5f8ba675b079a37100e95ca6817d858a71c98eb3a33117d7ee', 'hex'), '120801', 'mock-MOCK-RET-006', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-007', 'MOCK-MLVT-0001', NULL::text, NULL::bytea, decode('873e8fa5a7906c08393a751a808e6e1e8e8a272c1d94af2859dd087fa91fad44902515751a8be39d843ad6dcb56a41accad85ab390', 'hex'), decode('9702826122f54bb0bfd1e1257f62604eb77444a3cc073086980f8fa2563cae077b665812c20e', 'hex'), 'F', decode('94257d8a7dabf260f739d0e4de1b26abcbc6f3b73fc24bef73ade8a98e2808e52fb094090f6b', 'hex'), decode('fad5dac0c609383151000a8d18cac52a574987d7526f4f1558c50c1dcf9e6c38863ba0e532', 'hex'), DATE '2026-12-04', 'MY', 'JOB_LOSS', NULL::text, '12', '1208', '120801', '12080101', decode('8aa3163f4ac680c8382e1edb4a72cf50c03196f35a22dcfef95e22d9184bde35adbd60ac8c6ae01a55187de654dfe423ee', 'hex'), '120801', 'mock-MOCK-RET-007', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-008', 'MOCK-MLVT-0001', '7555cedaad8b787ade4b59891e4d31936f7efc3504cea5d0b0c2005783ddb24c', decode('302b1216b70366fb2be324608d18dc689e2643f50f06088bde59b52a6a71b2ebaa8119b1b9c25f46', 'hex'), decode('71a0bd5b86ad1dce01f2e6a1ff80f2b0531eb1bb7749064757c8c0c9b543f79638b2959008d8c68180c82cb48115c3645287879d11', 'hex'), decode('017eb29c74af0c83d457f4563eaa8b1f4ad26cb3150cf060c0836a507a0d683db6e7ca6004', 'hex'), 'M', decode('c584dc3cc1a58e2bf6ac98696a3fd12a9c9366821e2ddcfda95d597c488bc05871d59c3c609c', 'hex'), decode('f08c306f53faa9d1b35222e1c171501a6d4178a74f667c74560a374840bf170a80a1a6a7ac', 'hex'), DATE '2026-11-29', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '12', '1203', '120307', '12030701', decode('43bc70615106f0a89a606a997ed635cf47517ed7b7cdbdda509057dced60ada72e9b23ee1e2ec9397e0b69c2909a55', 'hex'), '120307', 'mock-MOCK-RET-008', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-009', 'MOCK-MLVT-0001', '093ec24a3fde160370005f921ba78b97e49ea21b3182a29758bad466a56d8530', decode('b5a5a7a160e16dcd7d6b778f140d44800f7e6a319ecbfc7dcb54d98d4a5251ce2961dcba59a7562a', 'hex'), decode('a73529f06dbde929076e2d5d7d78748fe00aa41c0a463cb1737704782527c3911adb3277e9f32723f0b7bff4a52dd6c8977931618fd4d8ac', 'hex'), decode('13d7e0d43e7fd50d558db8c6c0c77076401bc47ddcdcaa9515480ab85bcacef8f24f678de33e5d', 'hex'), 'F', decode('2bbaaa02fae78490b50e4745f8e5e8c8c3fa0304a93c5401c02984119308d903bf7f6f40c261', 'hex'), decode('bb85e4d604cbd24661d7907b9da0a27918c29bdbc41be45390f6c6d089784ca91434794c38', 'hex'), DATE '2026-12-05', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '12', '1201', '120101', '12010101', decode('cb910e397411148b27db7e06db7c6d08357af9df222127b1e18bed7cd89fca1bb08df114971dce02a06544bb71a5', 'hex'), '120101', 'mock-MOCK-RET-009', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-010', 'MOCK-MLVT-0001', '689313bf71bb4459327e620042a6e79f5a47a3ac80846caf411738cd6fbf7f05', decode('6f1dc11b1695d58c3268c7b0ebe7ebc8bf3f54efdda92c651e76a92dfb9b7bcae368a606332eca24', 'hex'), decode('6e1b91c6fec92c419484e845afdcb3ddf11a77cf534c60bbe4bc29fc33996b5f858fd9526e2dc5b2d6057c36533b730d6eff4a459f40ba5959fe494dd336', 'hex'), decode('66b19fcec6f5f557bf98d2f67971e8481704beb96a02f056ad73f6d39d66c1ddf457342a8604cc3ceb', 'hex'), 'M', decode('e462c57042d46816847b99d9e0459cf02a3c05d24861d33b4e89560029f7150c2f700438623b', 'hex'), decode('779bffa312fdc609973397b939c1ac5a89bc310b7290b53007dd126e9b39c6fff31483814e', 'hex'), DATE '2026-11-28', 'TH', 'CONTRACT_ENDED', 'UNEMPLOYED', '12', '1213', '121302', '12130201', decode('737b00c9fcb0ae1269183d499b78f3060ea911a495f64560b6b46fe82a458362c380bb29b3e983891b0536c060df8fe15e8bfd', 'hex'), '121302', 'mock-MOCK-RET-010', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-011', 'MOCK-MLVT-0001', '365ab4e2cfde4e48bf9595ffb49d4ff91444d9a7b6900ae55e5f02ca38e085a5', decode('54c90a9037f05e31eae2702754802ed8b28a8109669537cf269e0baa77c6a705b1b686681b246134', 'hex'), decode('74a35d981c948ea0ffa9286a8a737f8eddfa6e09a71c3f1054ad2b49b6b7d59738a937f7b18475c3088b21d2a051fa75326f0f40e0', 'hex'), decode('08f5ddfe1233379b8751db8aadf219b766e3ffe57969e3a9891c3c95a381286df556621048309b', 'hex'), 'M', decode('6322ec0e64701d779844226f6fa26951c86ed2245455d476ee59263922b15d798dc2dfa4a6a9', 'hex'), decode('95efb5ed9e5167499b707770326cdb371445b01e574fc40300fdeec57b26888ea2505744a8', 'hex'), DATE '2026-11-28', 'TH', 'OTHER', 'EMPLOYED', '12', '1213', '121302', '12130201', decode('0e14fa5cb4b2cf853df8cd8b04c4b339b8e32f113bac86880584994514940c3c6b6a7c9fbb', 'hex'), '121302', 'mock-MOCK-RET-011', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-012', 'MOCK-MLVT-0001', '9704cfc01a2ccc837c53ef9fbaa221c1e6088502024eddeba1ea1d4d2f84d449', decode('63b10a4c31fdbe2f3e3e4f8859703ca17d663e7a797e22f4aa7f7159deb420c8cd8a249713058878', 'hex'), decode('d4c00f1777b5a94236b98c600caa47bdbbb8fcb596d732f1ada8421089f0b1eaf9ad9de1baa60f1df336aa42909b04328c724124b1', 'hex'), decode('d3b8992629117dd2681e8fd8eebce18e5f2065727877b28a609d6fc4f264d5b0c4325fcad6d814', 'hex'), 'F', decode('4d30ca538ed64e82636a0e4c4448984cd6dc2bdf2362dd357d37a7c07cebd7461223473301b0', 'hex'), decode('4ff6226b02a0f704225c1e4afb726131948cd269855dcdfe4645bf146038e9243e082301f7', 'hex'), DATE '2026-12-06', 'MY', 'JOB_LOSS', 'UNEMPLOYED', NULL::text, NULL::text, NULL::text, NULL::text, NULL::bytea, NULL::text, 'mock-MOCK-RET-012', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-013', 'MOCK-MLVT-0002', 'f5624047f9cd61fdc3d04c8f7ed3aa174f13847cf9f5aedab1572bba464503c5', decode('537d20de5f37bbdb2150ca96fad6719bf22950e7bcf6ad8329aef3fc4bc17918e980bc3c8de8fd7e', 'hex'), decode('e9d596ff8fa2c1ccec039ba4f0d02c0cfc2593020da6c15110ec25458884a14352067fc9b517e3f367404efed34985bdb939', 'hex'), decode('465bce74ca374c1aefad9ff4a4d5c8a5a02cfc2e99782f8b4f0af028bd49eaeeedf373aca81f39', 'hex'), 'M', decode('7da199f1af0e315971d78dc890d81337e551f9a7c4157ecc1878818b968cf67df87053e2a94a', 'hex'), decode('11d8d209a01f006016d74c286450becd59618c0ff45968c73899e0b8c78de7aa876a221cde', 'hex'), DATE '2026-12-09', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '12', '1206', '120611', '12061101', decode('b1cc083e2060d6571cfc6ce593cd14dc117c7b4140b6209df8c451f0e03953b68fb7cdd3aadb6be77aba941074062d443968', 'hex'), '120611', 'mock-MOCK-RET-013', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('MOCK-RET-014', 'MOCK-MLVT-0002', '79849714b5296247623b0b7f22ceb0f986fbfd5460e8d96a47259f4aedc124cb', decode('c57c0c3059bf850f8322c18600b9ca32562d518e1204167cf547d29469eeb9d2f1b40868a8c3f24e', 'hex'), decode('65738d02d2ed13b494e3b7c19fdec82de258075b4d9e17811cfcad6366a1c981973114e7a2ee26ab4a646878862b8bb2df1f', 'hex'), decode('6b3c00592bd770dd27f4340d29a22dbb3d6b89678b3b298d61f61da4a068b5ff99aff63a', 'hex'), 'M', decode('18a1e6c36006bf903c2bb9058b471a8f8d302c16752c4e97994d4ac7180f5370f7b97ae4f6f6', 'hex'), decode('d06a0994fa2f128d03544ae50db71fe13e13c64210ee4287776dedf72f6573c34cc5fe2020', 'hex'), DATE '2026-12-03', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '12', '1208', '120802', '12080201', decode('c22b9945657d046a0590f585e5dc13df6a3dfd98eb6727b4c8cc7b05e93edea5651e163c72924390e880008f8d9a4803504d', 'hex'), '120802', 'mock-MOCK-RET-014', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('MOCK-RET-015', 'MOCK-MLVT-0002', 'c520483a5848a61fd21580be9ac67b5e3ef4992d18ef91fc646248d18ff78368', decode('22effbcc20aff67c5992f6cb54fef8449e6afc4835ed6abc179a0c9331352ba40a46f5f3081cf783', 'hex'), decode('6818b99fdca33d0b56badd3a18bee63b74d6732d43e7185472a4af1f35c4683800415cb4f0205938d3f555379696979b3ba7', 'hex'), decode('e4e278e76c07d29119a8f55de93f2d0a59eb05d4230feb387d8bcbdd068fe3651026d080748800', 'hex'), 'F', decode('4f33eabe1a943006aede9afc5686c08fc88b30880dd7327245e8482fde3995ad11a703380023', 'hex'), decode('16bc053655b34d7e9bebf7d6a7a50fb147465b477f981fd5600377c89282da45956e4eed7f', 'hex'), DATE '2026-11-22', 'TH', 'JOB_LOSS', 'UNEMPLOYED', '12', '1208', '120801', '12080101', decode('549cc031b8621f41497ee668ac3ff03cb82bb68880dfbd4c84d26352a03f4c46d481a2e142b713f922dbca971a', 'hex'), '120801', 'mock-MOCK-RET-015', TIMESTAMPTZ '2026-11-25T23:00+07:00'),
    ('MOCK-RET-016', 'MOCK-MLVT-0002', 'd6fa558a0ccdcbdd06ed12ac684587ab8169dc06802df0657c2cbb2fd77714e9', decode('91b67f17c7f4fcc8ba2f23ad12e5ea40035ed0a7a7705f92122acaa5129638b782f9f1cdbb0a37c9', 'hex'), decode('208c709c7bda48c585ec8d4ef1e3f6b1faeba85d14ff48c094cd43532c8c09227a42f24596819973fbdae230ce48c5d62518492b3eb60162', 'hex'), decode('bbd37d4a35d85897427c85354f773f848b84ce7cbac40cee193f7bc16730cc7a2d489d84a670', 'hex'), 'M', decode('94fd8d90974728f12404148656afeb2fe0bca2875c5f7b84a337b86eac1364e7e5621ad869ab', 'hex'), decode('9ea82059f5f3133486c0dc244d026635df4ee812e289dcc42132c44731d7d093fc63c3f6db', 'hex'), DATE '2026-12-10', 'TH', 'BORDER_CONFLICT', 'UNEMPLOYED', '12', '1206', '120608', '12060801', decode('6ba708cfb2bd12b2f86f9c4f77e5f63ab6fbc48e30d76f0825c64201b8e294df85b638c8f199d03e69412845ac0b', 'hex'), '120608', 'mock-MOCK-RET-016', TIMESTAMPTZ '2026-12-10T03:00+07:00')
) AS v (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, reported_province_code, reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, content_hash, received_at);

INSERT INTO images (file_name, content_type, size_bytes, sha256, created_at)
VALUES
    ('e72bd6ec-51b9-44b8-92b2-5b831e2a30a6.bin', 'image/png', 7397, 'e922c82a3c8f9e0dba113978b06a98fcb9f4935345496281aa7df0222b252b7e', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('f54af863-a133-4d41-9790-a03531b43a5a.bin', 'image/png', 15870, '4eaa5e1370f8b51ae493fb891359436c599b0d8679319dc03fcc544141a6a61c', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('8d7346b6-ba32-4910-952d-41eb52b7adf8.bin', 'image/png', 11840, '2d1b6f8f05719ef7529f33e1420621d4967e36480e7d6ceb104f0d08891a8fe5', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('683463b1-552a-41dc-9c7b-993c09315182.bin', 'image/png', 7640, '1e635440d5a5970ba6c507b712ad754b8a28bb282706b789337fd15c945c31b7', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('ae240038-167f-4fbb-b5a4-7eb680155113.bin', 'image/png', 15972, 'dc73e4b9b2497bec0dfd5a49a18ca2362100b917f06a86b7405d9760ea1380ff', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('fce7e03f-3de4-48d0-a656-fd0bf9e98772.bin', 'image/png', 7818, '2fd0ea73bd87bfbc8a0cc7366bca2036acc16cd76bfb6384f3d58fd2ef7a1314', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('69430296-8aaa-4003-977c-f29691e801b3.bin', 'image/png', 15763, '0b4f2215e4ec28b495c2a16659162461740d23f38ba9a53fd1321534ebebea7c', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('e19b8416-e07f-43fa-82d9-347940f33423.bin', 'image/png', 11490, 'a678db20e48972720cf16ef4e7a1fa62be40542c3bc519db97472d377e46b45f', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('109a4349-1c2c-4c7e-a457-ed7d5219e330.bin', 'image/png', 7704, '27b547ca7a50fd8275cc994c4ad6b39fff0e479d4f80f7932b51e159f7c0575e', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('55585861-ffde-40b1-9413-154f689083f6.bin', 'image/png', 16403, '5fe4d012c258b3fba974ba8afe2e3403f23d11514864da50f94718bcaa66b073', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('4d0e71ca-b0d0-48b0-8ddb-e70e144efe13.bin', 'image/png', 11823, '1c9981e5663398d5c7507ff16605712c83dd714a42a9c2d87c31a334b18e308e', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('26328032-0b63-4982-b054-49abda1156a3.bin', 'image/png', 12127, '4b3ec5b17e8eb832344c329021292aa271ebd264b953ce5a7dec020dc8502195', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('960067ef-fa61-42fa-9a2a-d9597feb7c93.bin', 'image/png', 12323, '3b630e5eba7184e3902ed006c2737177f93adb5994868068f746e96f5d5017cf', TIMESTAMPTZ '2026-12-04T07:00+07:00')
;

INSERT INTO person_documents (mlvt_returnee_id, document_type, image_id, received_at, delete_after)
SELECT r.id, v.document_type, i.id, v.received_at, v.received_at + interval '90 days'
FROM (VALUES
    ('MOCK-RET-001', 'PHOTO', 'e72bd6ec-51b9-44b8-92b2-5b831e2a30a6.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-001', 'NATIONAL_ID_FRONT', 'f54af863-a133-4d41-9790-a03531b43a5a.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-001', 'NATIONAL_ID_BACK', '8d7346b6-ba32-4910-952d-41eb52b7adf8.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-003', 'PHOTO', '683463b1-552a-41dc-9c7b-993c09315182.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-003', 'NATIONAL_ID_FRONT', 'ae240038-167f-4fbb-b5a4-7eb680155113.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-006', 'PHOTO', 'fce7e03f-3de4-48d0-a656-fd0bf9e98772.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-006', 'NATIONAL_ID_FRONT', '69430296-8aaa-4003-977c-f29691e801b3.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-006', 'NATIONAL_ID_BACK', 'e19b8416-e07f-43fa-82d9-347940f33423.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-008', 'PHOTO', '109a4349-1c2c-4c7e-a457-ed7d5219e330.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-008', 'NATIONAL_ID_FRONT', '55585861-ffde-40b1-9413-154f689083f6.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('MOCK-RET-008', 'NATIONAL_ID_BACK', '4d0e71ca-b0d0-48b0-8ddb-e70e144efe13.bin', TIMESTAMPTZ '2026-12-04T07:00+07:00')
) AS v (record_id, document_type, file_name, received_at)
JOIN mlvt_returnees r ON r.record_id = v.record_id
JOIN images i ON i.file_name = v.file_name;

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000001', 'REASSESSMENT', 'MEDIUM', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 3 Dec 2026 from TH after border conflict. Unemployed. Household HH-120802-0001 holds an active POOR_1 equity card, but its income has changed.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-120802-0001'
LEFT JOIN users u ON u.username = 'officer.1208'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-001';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000002', 'REASSESSMENT', 'URGENT', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 3 Dec 2026 from TH after job loss. Unemployed. Household HH-120802-0002 is in IDPoor''s data but not registered. Priority raised: female-headed household, member with a disability.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-120802-0002'
LEFT JOIN users u ON u.username = 'officer.1208'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-002';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000003', 'INITIAL_ASSESSMENT', 'HIGH', 'IN_PROGRESS', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 2 Dec 2026 from MY after end of contract. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.1208'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-003';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000004', 'REASSESSMENT', 'HIGH', 'ON_HOLD', 'CANNOT_CONTACT', NULL::text, 'INCOME_LOST', 2, 'Returned 1 Dec 2026 from TH after border conflict. Unemployed. Household HH-120608-0001''s equity card expired on 13 Oct 2026. Details differ from IDPoor: fullNameEn.', 'Visit the household and update its details for IDPoor.', 'DETAILS_DIFFER', 'fullNameEn', r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-120608-0001'
LEFT JOIN users u ON u.username = 'officer.1206'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-004';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000005', 'INITIAL_ASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'NOT_FOUND', 'INCOME_LOST', 2, 'Returned 2 Nov 2026 from KR after deportation. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-11-05T04:00+07:00', TIMESTAMPTZ '2026-11-13T11:00+07:00', TIMESTAMPTZ '2026-11-13T11:00+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.1206'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-005';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000006', 'REASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'VISITED', 'INCOME_LOST', 2, 'Returned 30 Nov 2026 from TH after family reasons. Unemployed. Household HH-120801-0001 holds an active POOR_2 equity card, but its income has changed.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-11T09:00+07:00', TIMESTAMPTZ '2026-12-11T09:00+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-120801-0001'
LEFT JOIN users u ON u.username = 'officer.1208'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-006';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000007', 'DATA_VERIFICATION', 'MEDIUM', 'PENDING', NULL::text, NULL::text, 'IDENTITY_UNKNOWN', 2, 'Returned 4 Dec 2026 from MY after job loss. MLVT has no employment status. MLVT sent no national ID, so the household could not be checked in IDPoor.', 'Check the person''s national ID card during the visit and record the number.', 'NOT_CHECKED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'MISSING_NATIONAL_ID', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-007';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000008', 'REASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'VISITED', 'INCOME_LOST', 2, 'Returned 29 Nov 2026 from TH after border conflict. Unemployed. Household HH-120307-0001 is in IDPoor''s data but not registered.', 'Visit the household and update its details for IDPoor.', 'MATCHED', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-11T19:00+07:00', TIMESTAMPTZ '2026-12-11T19:00+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = 'HH-120307-0001'
LEFT JOIN users u ON u.username = 'officer.1203'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-008';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000009', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 5 Dec 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'NO_OFFICER_FOR_COMMUNE', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-009';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000010', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 6 Dec 2026 from MY after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, 'MISSING_LOCATION', previous.id, duplicate.id, TIMESTAMPTZ '2026-12-04T08:00+07:00', TIMESTAMPTZ '2026-12-04T09:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = NULL::text
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-012';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000011', 'INITIAL_ASSESSMENT', 'HIGH', 'COMPLETED', NULL::text, 'DUPLICATE', 'INCOME_LOST', 2, 'Returned 22 Nov 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-11-26T00:00+07:00', TIMESTAMPTZ '2026-11-30T03:00+07:00', TIMESTAMPTZ '2026-11-30T03:00+07:00'
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.1208.old'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = NULL::text
LEFT JOIN tasks duplicate ON duplicate.task_number = 'TSK-00000006'
WHERE r.record_id = 'MOCK-RET-015';

INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)
SELECT 'TSK-00000012', 'INITIAL_ASSESSMENT', 'HIGH', 'PENDING', NULL::text, NULL::text, 'INCOME_LOST', 2, 'Returned 9 Dec 2026 from TH after job loss. Unemployed. No IDPoor data received for this person.', 'Visit the household and fill in its details for IDPoor.', 'NO_IDPOOR_DATA', NULL::text, r.id, h.id, r.commune_code, r.village_id, oc.officer_id, NULL::text, previous.id, duplicate.id, TIMESTAMPTZ '2026-12-10T04:00+07:00', TIMESTAMPTZ '2026-12-10T05:00+07:00', NULL::timestamptz
FROM mlvt_returnees r
LEFT JOIN idpoor_households h ON h.household_id = NULL::text
LEFT JOIN users u ON u.username = 'officer.1206'
LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code
LEFT JOIN tasks previous ON previous.task_number = 'TSK-00000005'
LEFT JOIN tasks duplicate ON duplicate.task_number = NULL::text
WHERE r.record_id = 'MOCK-RET-013';

INSERT INTO task_returnees (task_id, mlvt_returnee_id, linked_at)
SELECT t.id, r.id, v.linked_at
FROM (VALUES
    ('TSK-00000001', 'MOCK-RET-001', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000002', 'MOCK-RET-002', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000003', 'MOCK-RET-003', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000004', 'MOCK-RET-004', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000005', 'MOCK-RET-005', TIMESTAMPTZ '2026-11-05T04:00+07:00'),
    ('TSK-00000006', 'MOCK-RET-006', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000007', 'MOCK-RET-007', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000008', 'MOCK-RET-008', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000009', 'MOCK-RET-009', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000010', 'MOCK-RET-012', TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    ('TSK-00000011', 'MOCK-RET-015', TIMESTAMPTZ '2026-11-26T00:00+07:00'),
    ('TSK-00000012', 'MOCK-RET-013', TIMESTAMPTZ '2026-12-10T04:00+07:00'),
    ('TSK-00000001', 'MOCK-RET-014', TIMESTAMPTZ '2026-12-10T04:00+07:00')
) AS v (task_number, record_id, linked_at)
JOIN tasks t ON t.task_number = v.task_number
JOIN mlvt_returnees r ON r.record_id = v.record_id;

INSERT INTO task_activities (task_id, action, from_status, to_status, remarks, performed_by_id, created_at)
SELECT t.id, v.action, v.from_status, v.to_status, v.remarks, u.id, v.created_at
FROM (VALUES
    (0, 'TSK-00000005', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-11-05T04:00+07:00'),
    (1, 'TSK-00000005', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Boeng Tumpun Ti Muoy', NULL::text, TIMESTAMPTZ '2026-11-05T04:00+07:00'),
    (2, 'TSK-00000005', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1206', TIMESTAMPTZ '2026-11-12T15:00+07:00'),
    (3, 'TSK-00000005', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', 'Nobody at the address; the village chief does not know him', 'officer.1206', TIMESTAMPTZ '2026-11-13T11:00+07:00'),
    (4, 'TSK-00000011', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-11-26T00:00+07:00'),
    (5, 'TSK-00000011', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Phnom Penh Thmei', NULL::text, TIMESTAMPTZ '2026-11-26T00:00+07:00'),
    (6, 'TSK-00000011', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1208.old', TIMESTAMPTZ '2026-11-29T17:00+07:00'),
    (7, 'TSK-00000011', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', 'Same person as TSK-00000006; registered under her mother''s household', 'officer.1208.old', TIMESTAMPTZ '2026-11-30T03:00+07:00'),
    (8, 'TSK-00000001', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (9, 'TSK-00000001', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Tuek Thla', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (10, 'TSK-00000002', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (11, 'TSK-00000002', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Tuek Thla', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (12, 'TSK-00000003', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (13, 'TSK-00000003', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Tuek Thla', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (14, 'TSK-00000004', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (15, 'TSK-00000004', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Stueng Mean Chey Ti Muoy', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (16, 'TSK-00000006', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (17, 'TSK-00000006', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Phnom Penh Thmei', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (18, 'TSK-00000007', 'CREATED', NULL::text, NULL::text, 'IDENTITY_UNKNOWN v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (19, 'TSK-00000007', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: MISSING_NATIONAL_ID', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (20, 'TSK-00000008', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (21, 'TSK-00000008', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Veal Vong', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (22, 'TSK-00000009', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (23, 'TSK-00000009', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: NO_OFFICER_FOR_COMMUNE', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (24, 'TSK-00000010', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (25, 'TSK-00000010', 'UNASSIGNED', NULL::text, NULL::text, 'Waiting for an admin: MISSING_LOCATION', NULL::text, TIMESTAMPTZ '2026-12-04T08:00+07:00'),
    (26, 'TSK-00000002', 'COMMENTED', NULL::text, NULL::text, 'Brother uses a wheelchair; plan a longer visit', 'officer.1208', TIMESTAMPTZ '2026-12-08T11:00+07:00'),
    (27, 'TSK-00000012', 'CREATED', NULL::text, NULL::text, 'INCOME_LOST v2, follow-up to TSK-00000005', NULL::text, TIMESTAMPTZ '2026-12-10T04:00+07:00'),
    (28, 'TSK-00000012', 'ASSIGNED', NULL::text, NULL::text, 'Automatic: fewest open tasks in Boeng Tumpun Ti Muoy', NULL::text, TIMESTAMPTZ '2026-12-10T04:00+07:00'),
    (29, 'TSK-00000001', 'RECORD_LINKED', NULL::text, NULL::text, 'MLVT record MOCK-RET-014 received again for the same return', NULL::text, TIMESTAMPTZ '2026-12-10T04:00+07:00'),
    (30, 'TSK-00000004', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1206', TIMESTAMPTZ '2026-12-10T13:00+07:00'),
    (31, 'TSK-00000004', 'STATUS_CHANGED', 'IN_PROGRESS', 'ON_HOLD', 'Phone switched off; neighbours say he is at the border market until next week', 'officer.1206', TIMESTAMPTZ '2026-12-10T15:00+07:00'),
    (32, 'TSK-00000006', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T03:00+07:00'),
    (33, 'TSK-00000006', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T07:00+07:00'),
    (34, 'TSK-00000006', 'VISIT_SUBMITTED', NULL::text, NULL::text, NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T09:00+07:00'),
    (35, 'TSK-00000006', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T09:00+07:00'),
    (36, 'TSK-00000006', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to MLVT: UPDATED', NULL::text, TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    (37, 'TSK-00000006', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to IDPOOR: UPDATED HH-120801-0001', NULL::text, TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    (38, 'TSK-00000003', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T13:00+07:00'),
    (39, 'TSK-00000008', 'STATUS_CHANGED', 'PENDING', 'IN_PROGRESS', NULL::text, 'officer.1203', TIMESTAMPTZ '2026-12-11T13:00+07:00'),
    (40, 'TSK-00000003', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.1208', TIMESTAMPTZ '2026-12-11T15:00+07:00'),
    (41, 'TSK-00000008', 'VISIT_SAVED', NULL::text, NULL::text, NULL::text, 'officer.1203', TIMESTAMPTZ '2026-12-11T17:00+07:00'),
    (42, 'TSK-00000008', 'VISIT_SUBMITTED', NULL::text, NULL::text, NULL::text, 'officer.1203', TIMESTAMPTZ '2026-12-11T19:00+07:00'),
    (43, 'TSK-00000008', 'STATUS_CHANGED', 'IN_PROGRESS', 'COMPLETED', NULL::text, 'officer.1203', TIMESTAMPTZ '2026-12-11T19:00+07:00'),
    (44, 'TSK-00000008', 'RESULTS_SENT', NULL::text, NULL::text, 'Sent to MLVT: UPDATED', NULL::text, TIMESTAMPTZ '2026-12-11T20:00+07:00'),
    (45, 'TSK-00000008', 'RESULTS_FAILED', NULL::text, NULL::text, 'Could not send to IDPOOR after every retry', NULL::text, TIMESTAMPTZ '2026-12-11T21:00+07:00')
) AS v (ordinal, task_number, action, from_status, to_status, remarks, username, created_at)
JOIN tasks t ON t.task_number = v.task_number
LEFT JOIN users u ON u.username = v.username
ORDER BY v.ordinal;

INSERT INTO task_visits (task_id, form_encrypted, saved_by_id, saved_at, submitted_at, photo_image_id, created_at, updated_at)
SELECT t.id, v.form_encrypted, u.id, v.saved_at, v.submitted_at, i.id, v.saved_at, coalesce(v.submitted_at, v.saved_at)
FROM (VALUES
    ('TSK-00000003', decode('e1dc59c34704bde179b7d3629353649d3d086ecd63660cf39c23efd5b692a755152ad05e3cf29fbe64f095893edd4fdc57cfa5b00484c3e24d19588e42d90d077aa08ad45f4977c4eaa70330f4564906d0947d439ce21750e3038bc23df509c3175586aea13841d190ff1a76282c6e6c526a450f6840850e74c80d54915c9f368251100e2ca06618a0a4628f5764d2bc4f4aed8562da9256791f49ebdef06fca3e4dba3c1e18a6684afdafe606c71f5fdf43b54dc61b45562cfffe5643eab189c78bb9ca4685db447e2a02a091b2aff4a50c2cf8a41fda45754b12be79464d9a4ebc34f2e8aad0f808374ad1f167a0d21d80a5ea88150a0ba2cd58ddd870e53b7912038a3a453b9a5ccc4ca4a9bd3689af12f9d2133df1e8148476e0172e8deba09f47f79f01b502f64205589c17698992a2946b9cabf107cced1993bbb67cc3dc9f2a8262f73827ca1543e3955a466b3906ce6a049fa5cb3227349f8f99306226ad2ead243bcca61f22e8ba5cd59685f66f3242c52a989f035416efeaf8d5baa07dfd08b6589be2abe7fd47eb743bffd65b2b8f10c04965ba2e47d5a28a3936fb9032dc9756a3c5bbb2fc6dc973005f393ac376715423f81611e878d12bb868ac6cea785e0e5fb23ee88a9886d15ab749b7970962891ed4695cd77ef7919a4bccb7e9d234f1dbab94fb35e90382599e7cf311d1141d13f1b8844dda1dfa713c077e23740a2f36af62d25eb2bf1f83e5d17a5501a69d4edfcf44bc2f0af759225539a393122712bdb50dd4cd98e7b5aa08f834801552f2912b7c9eb93c29fde4262c50f4c66aa9499f627802f90a3a0160dbe8688a5a37de2b8d9ddb7e212dcca5d2b604d7ea23ce4a0f946b47c3c97b56323e30c633ffe0b62148c3c4047ecdcdf359eaae08e89df13368d567c8cb59d2bfec21d5ed4131ff329b3163a61abc186a8ba714ef43508818edc89075dec37320e6832dc34429306711bb08669c755e301f138b5baa', 'hex'), 'officer.1208', TIMESTAMPTZ '2026-12-11T15:00+07:00', NULL::timestamptz, NULL::text),
    ('TSK-00000006', decode('cefd2a73c4108e04803db70a7d2ff5c4c34c7ed868b9aa7cdf8a0af29fb75968c0b828c905d95f79016b2c236130cad66e20eb774ee83d7c1dbd9d9bd067bead17208c83e533b844fd2cae38abc01867b82e67007911c512b7d6125ee59367e4b0b99e6fd475cbf57bd26ae65680cde3a96b00bd8d87a9c90729f1028b133f73dcb59bcb0ba336d80028337b441032223abdff134dc16649aa44a4daee768b4a6f1dcaea83ab39cff115f473c8a9e298671b6a0b3de2c0029afb152aa1f0e43658932f1354051f75634eeb30d7703e1bb72a79681b75f7e1678a411fc5b07a21401b5599f5fdf871f669c6cbe0d4d2df2469ec3a96d9bb052ecc4830d82444e48159afef33c108a16ed6e5257e50b4977915cb339ee3dabb9d333b3abc5dd2b9414c7bcc0ff33bb834b6a462ef8c55c6c676b1147f2d4f60c2f0f91ad2dc8833cc5daa880eb83ca3b6d85cb9c8b87be08ff857c77fb35750f4eab08a1b580eb314b76fb7885ca060721df2c11b31723db524cef74d97900364868cb223466462b73246738097730f9baa22372812269d5a1cf1e339ec6c030b1290672fe4f5b414db3465907db2789eeac10cb83adba750e9f251ec8dd465aa5db91e95dc6035b04f733976b615f59f3807ded1204344618f517cd8466317f4a6fea5678563c3b5d8686cedde24e567572208be91161cb8bb1d7363fd5d16371c5cfb26f1ab2373e8bc54d85565bfb53fddfc2b5b1277bc081367dda9ea946f135188a189c33aefdfa40bb66c33c11ade0061d1efd51eaef002bb077b9105f4378410a7583869b19c640c921a4c13baa7d1d5e21a1988e330979ad323929a9d1b941f56231f9ca2a679f22d17c13c543bfa6630f8926b56ba5572d1ebff6a8e138baf2d0a864d3e06f3d3efeff3f8096a0d1080a5e3be00d50f0bcee40bbdb64209f0899fc3ad4d918e00a3a88f6efe403c347058f1fb596edab4174a8099e06d3bd78f74bccf91b789ededcdca49d224e90d33b570e6dcc50ad924350dfd1180f6b5b1e034f87c9d59acd85c85df6c4fd5bd608d77e7bced0a9d15ed498d36379fcb958756659aaeefd12018d831d790e8e25a5c1a9f0c830414f4a3477fe0a36b5e88271d1b3e49753ae762b64b0fe376bcc948e0f7e504c3c2b9645a79d52d83ca0a08ba09889a164e0dfa3de30180b069f6195f5cdacfca05de1121c732ecf322b75adc1c322d10d50f02b69528b646b48cccce0573917ce204e53996d5d49d07c6be70d82e821129d8364fe6a52b1d36acc850f8f2b4f6c77953958f461c26663aac00bc5e8964196259620a87303090ee7ed7d71f67407aa740f5fdc8327b7e01421c58f0b8310e6a79be9069f39342a5f3c4634d76607803c9898cc625c620eabf0f2debcda1bc0f11af35e3e738bf1964f5dba6927a16e71107526ce60851eef85b60d8d13be85fdb36cc2ea110b7720783601e9d2e310e2fedd3e7b3b388cab45061c6a998f5ef8419b1af26ee08593c985dc2913a6680cc6797ea0fe1482d10cba227c3753ca3324e2adee1df79bdda8a9b6dcc0b9a6b060444f5d77334b29b45909abebbba8dad8c31fd9d09eed2105df83842d6e18e90be202f16c21bede86716e3b68a4431e4f13e5c853db0a450e731a5b542eb023a4cbcacafb1018229436d7b111987b6b8118ad6d2d9d95b4fe5af1e1a4c4f09b235ca9935d4f14b', 'hex'), 'officer.1208', TIMESTAMPTZ '2026-12-11T07:00+07:00', TIMESTAMPTZ '2026-12-11T09:00+07:00', '26328032-0b63-4982-b054-49abda1156a3.bin'),
    ('TSK-00000008', decode('bc5c18b445080ddf5c77386abc9bcf5edb4f17451307df00197f74e5aad1700142e188e16f21d82ef3b3115f13872166b815c1a0fbd609eac0427a1e8f9bdc380e461be786ba7e7f7944cd7a013fe8d50f8f06800f8c101151726d646432e0dd3f8c7235a5b2119efbe6f7b36ed13537b5f917515e21e57b287f1a82023cac5575c408b429bc9a02e5d9f38ef0825f33ee7526313070be0dea2bb379eba93b29fc3de95a25805626597efea7b1ca4e2c816ec82a147427ba3e54d6e1e5bfd2b44547a24f0445e5bf7b37f7ff13d49c16ded8fb7953c5321973d88cb9b69a1928ec24d658c68948acc8bac44ad8d91363f427359aff7b9be6108ed74d36b6c7f6801343d8357f1c7bd77f7e6128241143897b280c7a37bada711ed0bbbf1bb5792bf225f31b09bac2c4f662f4430fa9fb3a7fbb02b1364373d5fe20e4379e3cbdb3d283acc919c26d2d2983d785fb57563d9e97c70aafb917efbafd3957a51c2c51eeb8cc55310a85f3ce22901a7cfb355f4e86f39a484f295599d8f6400cd51bc2dd69e9404131025d9210152ee35a21258f7eed9f639a054d33821ed8f4f23bb5635eaf8eb79cf3935f4f479f2afc87ac5b49d56ccce5305afeee27c1259b66961e5141572637b246517bc8bef175993668a9febbb66d3d651024e9146736de1b4cc8f1648f9adbbc6b8e108dd26ee85ad939f8b0f6869b4834cff916f7e80131d44b09c9c0fa64814010b6b63bb0fac735ffb10490eb9c39913bd759ba0ca7624d5cc6e7498eccdc1ee6cd86de1980d4d410732c3e172658ae714aed538fe38f05ecab1027273ed39c5945eaf7775209a93c5470fa8d6c2c8c86aeb729af1911c7519766596f99eca204ff7017a75b992da0a7057057fe840d9178db47ab875f67d32f3e21495902d3aaeb0c63cbcb622be2661f9e5bb7d2940fe32bbbc838190423ee9e15912d9c049fa0958f6ba2e6d2ffafcf3259465bcd9a2a93b34ad0203406c4b52b9c45f2c867074eaf449992bdaa556d1e92ae7cb972f3da84caf108b54266efca9af265d4cc2093a265ca290646ad06f98687145f7a18be9a9a905ec437e8e3c8da467ef96c282051318f2222e8d0b6e3b6ac0f2dcfacd57c8e35a3f87f528fa32edad58a4a949999eb71e3c28c8dbaac2ebb55b151209f556bcf9294f4010b13b6f054ad7206357edc12121d20d5dd52a1110460ae55b982fa4a19bcc975a5ce328d9845ea9ba510ad769ce1950d014bd41f28d8c64912373ea2dbdfa4d21fc333e4ff32f436f6d85119b647f9eec5ff939badc5ab88ad8dbf8a1c0099d5bee32374', 'hex'), 'officer.1203', TIMESTAMPTZ '2026-12-11T17:00+07:00', TIMESTAMPTZ '2026-12-11T19:00+07:00', '960067ef-fa61-42fa-9a2a-d9597feb7c93.bin')
) AS v (task_number, form_encrypted, username, saved_at, submitted_at, file_name)
JOIN tasks t ON t.task_number = v.task_number
JOIN users u ON u.username = v.username
LEFT JOIN images i ON i.file_name = v.file_name;

INSERT INTO submissions (task_id, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, created_at, updated_at)
SELECT t.id, v.target, v.transaction_id, v.payload_encrypted, v.status, v.last_error, v.response_summary, v.sent_at, v.created_at, v.updated_at
FROM (VALUES
    ('TSK-00000006', 'MLVT', 'PONLEU-MLVT-TSK-00000006', decode('555e550283c9acd43a62d4d3bdfa1d067bf215dc42c67d862a215a40fcbb1a1a89a5a7b267ba0df40030df16e1cb6049f4272ab5e1168126422c987b9b479902c8368b612af7e84d4a1d4cd93df632a1ced9ad9ca2fa90c209852d479949e4f05890f21aeb9084fb17ebf3406fe83d5bb750ae93e587af9d6f1a7e7db13bd2bfd72589c054a347b652b306011c8c2427b57d2f72fcdae74f6ac0ef47d37cb237e3555091f1f97baf10f03973f5308942d45aed4e35d3e1a2359eb3838ec17815a5044736d37bf6dc5059c877e935a6adda15b6a80d6edb6567d5fc651c9b3bd7961ea7071dd8d6c2e8d8bfe44a2904777f05f750e3470af6e5288abae45e8ce390965b99fb5a0b370af371b665b146501f890491f928be1501dec850ef5b8a8c0aeb7b378a07c2de582562739b5255d81bf246e21402585fa3ae3883747ba2c152be3b393d62c6763d438e4e30cdd286c565bed94bd72f294f8318d8f4bf2d6b93a58b366523af6d947d54cb1df095a642cf8364dbbdb336e8399017db1dd3241e07a6f8443a6d5c1a07b45d1cab2b9bdb66f3b2d8081c8cbafd97d99d2b5148dd035d8c0614c04c7b518c1a87ea9d32fade4f2c5d7d5941254a55f7d72739e02073a27be7e7a23479a87254a2453cbfe4c0de2a2c7799e3f1517ae2640b8228c23256e912dd929339dc0ee2741f27633683c89212e3115f63f9b9ae641966bcb5cfd1f74d6c668f764ea6e112978c84e95824b981c9da8268e02ffd6aa1d2170ffdeadc8444fd9f3a35effe3d7d597d43ea260230db41393030519817ae5ca41d36829d6ab0204656d5370434287921af1a88cf33e85f8dd3a32ae73c8b6d5f59e3c0c40a0aac89f2a4e3afe4de1ba12ee7dc86a04ee3be5cb1a0eb72905e67f2ef7e8d3637fa431b42ce101e0eda000ebd48e4d5f927500dcb9f5ac39beb0fad6c73789c5afb34b25dee52d29ff3b9068dd7cfb6dcfeba5c1ce1813bdfff6eaa208abfe66ad37bc3fc495afe2871294b8032a7d061f81e9104195561c24253b030636db089550fc70f5324613f1cd2832b5c692ec139bf4f0bcf9f9deca309d66271bfdecbf400435882f6606109cd3e66640ce30851b31a90f67fcc3c2d763a639674d4f62d25363039f6fe2a0055debe909a0da4bc1e85bb6055f1c712b4858adbb3', 'hex'), 'SENT', NULL::text, 'UPDATED', TIMESTAMPTZ '2026-12-11T10:00+07:00', TIMESTAMPTZ '2026-12-11T09:00+07:00', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('TSK-00000006', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000006', decode('74156b448345bae473b30c37c8ce512324af5fcc6275f51bf59ad29d3dc5d9d9f808fc240d7b9f4e8bdf8a087eec7e0b92858f482b3b8388a8943368b1b8f3c32d539ab1c4ec7247370a19fe17e5d27f702432854a37b411cbb7663e2031494721ba5b386521e47df87533ab0587137c81808da5419ac30666b26f4599589a56b88cd211f48a9375df0ef3ccef2b8f665c91af77bf9efb55f6c4b5c0f24be06e76129efb4da8f7f7c3213cb9f94dfb7360f59400992b2f8f3c1ea7cc7db6b89a5a0258f533c86d936416e4425189e032be7d5eeb0c5a182f75d5aa4f7af3d67bd1607f19c573558947c81a9aec1dfc8545dd83de07a6beb3ed08925cb563ab965fc61aa4f357cd2e6798b1d55cbe4086ee160e5d66709ab683232f07d88e347036f0ae623ba17c23f281fa5d8ce94eebd92d5c9b16f4da52b3ff8128a1fb265083c9d4ea5fa6f66415eec3118f1a964ea9c48f1c0fcff248c48f19f3dc88363d77b2efe31531923655b0cf3264f40209d512ba55704ecdfbda4471520a4a78d7abdc18fb8903c2ab5ae1d1d29321a7140c932c2c9947d02c56197603a30cdcd15c096f1d2ce74bea2f57ae7973557cdfa5b0f9d31f0d9c610c61419f22110992a24e6cc8fa6e7cf73ffd96b0bc886472a8c04bb49050018443f8f5b51e10d0ab2d23456869bfd33467d1e62791ee6bdeda699557b01ae7b570eade7debaad7d3dd03e04985cdead20f9885328259f16d49b7b9870c1fa185c7b1c2882cd7bd4fa12eeaa8c7dfb3c58ef57888607598b12b9d2e58f5c542ded01522ca0436ffaf21b7c3afe3bfd5bffaaf49fdab6e4df370ed945d45074fdc501bbf50fce32f00f3d3dc89e66c25e527dbc133148af6b2bff417b0fd2f5e7245e492c065ed64b0e75a145c3b54dc830804333836ee4ee704f5b5495ac4a27428a87bc95134acaf13c08fc114d53ec1062d5de72dae8cb1c2849cbb76d3aacbb4508e7cd9ffaf16f069002a9b75d39d26e73440fdfc120805dbbd0742fc7a3502810c3eed6970421b5f35a3a8deb8c3b39b365d780420cd710a54f42eacd19f9a0c44e6cde5f411fdd74f55f9bd2f566aa98e956ee52136943fdbd29fb24a7bb90d9c5c4c280d5886c5dc58437a1c896c397d8387e46c839839c706f09675470919e6fa663c76c18b56bb9d1f21c2a1c13096e495e192b3993b7d2aa185d279d439d770d47668388fce06d7533dd329d5cbfe12675c4112d5d8f970c4826772dfcda19484a3b960de8a59779fb31b19e43fe1b5690115644a2588e89f0fc9b5aebc234bb6f60df526f0d229274912442f41e716c22f2fda78f4418b354b8b6cbab1431ec0b95f88a45c5a467dfd388088d676393d7dc965ec6f745fe5d099a07e3769bf476091a81d704ac81e42219fe4161444209b976a50868ad54ea04c8385410a6d075255bc9b4d3c81621c98f74deed6b73c96446e9e7be41a11035a8fc9ac658f8f2a8bf37f5ca6916f8824a138555fde2b07a90d978294282cac764606d0f1dab2e67e52a8dd3e40b4308d22bffa379dfe3c237f0efe6090c64f651db8fc433aa37a71b6933eff1527332f6beb7ec60733c150620b53ef6687e22adc48445813a6687b38e693798a115bc5b6a4ddb888d083e4f356b70b24a533155c1cbae1017faf814d2ef19fed014a7c11652578a9448f683a79d3fe616878a42319164aaa6df5650adad5568a2a0e6ed079d02dd3e26913865ef2e041e844b24de4ab82daafd63e2d045d6131f38bd303a69b54fc5d07600824d85aaf183295da2361ac', 'hex'), 'SENT', NULL::text, 'UPDATED HH-120801-0001', TIMESTAMPTZ '2026-12-11T10:00+07:00', TIMESTAMPTZ '2026-12-11T09:00+07:00', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('TSK-00000008', 'MLVT', 'PONLEU-MLVT-TSK-00000008', decode('0940aac411be16805019ce96c8c8ef5d2ec7df5ae6943c832fcd5ab18ab3ac57416182c337f271d950242a91272f934b014e56ebf66eab10ff13f0669e4d361fcd4c5cdb23c7af4704a301ae856cdc0710913bdea653074ad824a5ab02961a8412080a5deea03db357e9237c05c7b86f9f6b7ca969c624a47d187efd281f183d9e0adfc0563c660b7952b2750598c00a136b71842a15aef2c7921ad8fc5fc419a8259ab3e271fddc8b51e1ef778e29b5b95bf9a28d0843d420bd3775b7f1087a2c0b467cdf144a0b23585cb5da0b8dcaf65126d321dc6ed3ed28282af2008dc21cda3540c6364ee81225300512a020ef018085b62e3b68b9c02bc09dfcc6166b6ecf05f2e9ff3ed0f74f6341027d1de32858e757faf769c20f667ee7b305c0148ab072ac1c24e7769b78cd2f4265b5ddddbcee3858d414937a7a341ef406e85ddce724d342d1664bec6652c216802d405c5f25c5c1be8b66035a37233e86a2dc654d9acc6c416005dc8f1feccc1d7b8338e6513ceb4e8f67d2bdf4b0558416d430848beaac05c2b28dbe0bc58a97cc02404ac4266f18436b9dec9e41fcd09102d3fc7b548a1143a7261d3b95d0f3f31a8721f9275aa522f6662202adda78e4c13f19def43cbbc89025fdbb47cc34eb8d960f6ffe0e80221832853cb0a6a184a42332e2bf5d5e1ee4028ab3fc721411676d5689e6c7ffaef2a10f6f762838e2ed23bfec1043f467e7eea2f3fe28440f2a2d4e0e5e6b820b5e95d150fd402c9d54f1da90b07de985898025920bc54e096474bee03cf111b0a9fab33e48541a30b9f29ccf748b61f65ce11dd10d7ac16b3ce767745e22db278a995f1b7edbabca73d1103e30869f36fbe727f7a9f7f3b0a253120ecee6f3c1bb83d3a5f05d5909094d54fb21e9f26fdadf739d360d2a65742cdae802e6482dec3631007cdb6e507c3b0281d49f476c0cf427adc060311ac2cc7b2925d169b19990a1bbeeecdf142f0a106e29fee0eba211a862b608a7b73f', 'hex'), 'SENT', NULL::text, 'UPDATED', TIMESTAMPTZ '2026-12-11T20:00+07:00', TIMESTAMPTZ '2026-12-11T19:00+07:00', TIMESTAMPTZ '2026-12-11T20:00+07:00'),
    ('TSK-00000008', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000008', decode('c4474d3b75e904a1007f722baa69cbf6ac81d3715174497ba50ebfc66292fbf3399750ab276e1a00b2342e0a204162502ea33f78704b1dee0d4792ca849664ae15b63996315a07d4c77b23d3d3715c6c65c6baed7bcc104239df773831b20c4ae14fe2209c7ade6765d05873f06cfb1d1ca2439ac7fad2c259c0c1fa9c0be8f57de3b246b8ed839bdba0034cfba7ecdbec2f322658a4190c8774dfd73257bf4b50212331c67ed4c115bb1ceefb94c3f2ffd597cf63394a49d40eafd7306d1c1a63819416d6b5f83733468f9090450dc7e06c2f9e0fc9eaaa26a00a8fe768c158991fd1435e61802a489e42e4b47a0dcc617dc03293978f84a685712e3f66fba727b3eeac5fa5b69f8e31ec7b677a07254995cc88eaeda50eb84625373f6a0297d80cd4fe65749c28672a38c30f2918b0983f87b962bf6b2b400aa4db1197dffed3f22568225b2f79a230ba1b98a70092dbb0366004d6b6e98c2f2ced4f18f79bb591d0a4f5dbffacb5ffe6eaa465a8a07a95558108b17e04daed5a91af0db5534a67bb638c6dfbea84d807f74d483cd2401ada599fd7cd5af7008b6fa25ce09a9c11857c681ff2740966414195887870c74fa8d9dd29abfe01dc247fb210d7547f72c63736487befbc332ecba4d25a43546c46e8a206de5b18dd9958c18c6820e5ae14f5c26f934162b5a4dc26a5f449ce860957ab7117b12985e4e8efba0a6d2f9392a16a6777dd2c6a3f6cbbaa25d863004fd516b7f0f2036ea33ff1ddd3dffe71df3086f59f9fe3b0c8162751e4bb0a427abf7c3c5fa343c91f0ff680faeb3d0525c69d8b7c8734c8f6dd2fcf06b138d3c0b036bd489079c6bf13a057fe04701cd4ef25574a5feedc4d40cdd989124a10400db41ad84ea00fedaf68e760b0680755a6f47883d22c27b20a3d90e2ceca2e2f2603feef23cc4a468c13560edb32a37a849d2663de29c325da809a773976763ea186962460d80632f4c6929abbb7bd7e3ab236d77b84c010df4b3c57d8730b16221a355bb7796371cdf1be2ae6503d8202d9b0b974d647122c8b5051a0ed5f1899217b750e2e8503edee9f756fb40c26438f067b573600c22682985e63115f868e5f9f3bc1596c403e041c94208359707e6321c58233d06fce1cd853596ac29c59adac037ef70f94f6ce572c25e97cd230ec6727e0b51ef1d37931e838e2dac65f9bc5d9216d32ced05ebd0ad85c6233d75ce9d436eff9b3d3fc6aee324e4ac4cf6cfa560a10097e276509e4c7ce060aaec11e548ac793c5053b1636cfcea7d359904ce45ffc4d7659dced4eb327b92d68ae1211c95524418ec84e6ffddc927b2df884052e9c32a9c90f47b4a286ae6ea7454527e838256bc88938d8c4f16eee8e29f7ceb8947f94bd5cb34bca37bdd0b0a8', 'hex'), 'FAILED', 'ServiceUnavailable: 503 Service Unavailable: "{"result":"UNAVAILABLE"}"', NULL::text, NULL::timestamptz, TIMESTAMPTZ '2026-12-11T19:00+07:00', TIMESTAMPTZ '2026-12-11T21:00+07:00')
) AS v (task_number, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, created_at, updated_at)
JOIN tasks t ON t.task_number = v.task_number;

INSERT INTO exchange_logs (direction, data_source_id, transaction_id, record_reference, field_names, outcome, created_at)
SELECT v.direction, ds.id, v.transaction_id, v.record_reference, v.field_names, v.outcome, v.created_at
FROM (VALUES
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-120802-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-120802-0002', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-120608-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-121302-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-120801-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'IDPOOR', 'MOCK-IDPOOR-0001', 'HH-120307-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-03T21:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-001', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-002', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-003', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-004', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-005', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-11-05T03:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-007', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-008', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-009', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-010', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-011', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-012', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-013', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-014', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-015', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-11-25T23:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-016', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'ACCEPTED', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0001', 'MOCK-RET-BAD', 'recordId,fullNameEn,sex,updatedAt', 'REJECTED', TIMESTAMPTZ '2026-12-04T07:00+07:00'),
    ('INBOUND', 'MLVT', 'MOCK-MLVT-0002', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt', 'DUPLICATE', TIMESTAMPTZ '2026-12-10T03:00+07:00'),
    ('OUTBOUND', 'MLVT', 'PONLEU-MLVT-TSK-00000006', 'MOCK-RET-006', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,skills[].code,skills[].yearsExperience,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('OUTBOUND', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000006', 'HH-120801-0001', 'householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('OUTBOUND', 'MLVT', 'PONLEU-MLVT-TSK-00000008', 'MOCK-RET-008', 'recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,skills[].code,skills[].yearsExperience,updatedAt', 'SENT', TIMESTAMPTZ '2026-12-11T20:00+07:00'),
    ('OUTBOUND', 'IDPOOR', 'PONLEU-IDPOOR-TSK-00000008', 'HH-120307-0001', 'householdId,registrationStatus,registrationUnit,assessment.status,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt', 'FAILED', TIMESTAMPTZ '2026-12-11T21:00+07:00')
) AS v (direction, source, transaction_id, record_reference, field_names, outcome, created_at)
JOIN data_sources ds ON ds.code = v.source
ORDER BY v.created_at;

INSERT INTO processing_jobs (job_type, mlvt_returnee_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)
SELECT 'MATCH_RETURNEE', r.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at
FROM (VALUES
    ('MOCK-RET-001', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-002', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-003', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-004', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-005', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-11-05T03:00+07:00', TIMESTAMPTZ '2026-11-05T03:01+07:00'),
    ('MOCK-RET-006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-007', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-008', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-009', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-010', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-011', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-012', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-04T07:00+07:00', TIMESTAMPTZ '2026-12-04T07:01+07:00'),
    ('MOCK-RET-013', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-10T03:00+07:00', TIMESTAMPTZ '2026-12-10T03:01+07:00'),
    ('MOCK-RET-014', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-10T03:00+07:00', TIMESTAMPTZ '2026-12-10T03:01+07:00'),
    ('MOCK-RET-015', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-11-25T23:00+07:00', TIMESTAMPTZ '2026-11-25T23:01+07:00'),
    ('MOCK-RET-016', 'FAILED', 4, 'Household lookup timed out after 10000 ms', TIMESTAMPTZ '2026-12-10T03:00+07:00', TIMESTAMPTZ '2026-12-10T03:04+07:00')
) AS v (record_id, status, attempts, last_error, created_at, completed_at)
JOIN mlvt_returnees r ON r.record_id = v.record_id;

INSERT INTO processing_jobs (job_type, submission_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)
SELECT 'SEND_SUBMISSION', s.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at
FROM (VALUES
    ('PONLEU-MLVT-TSK-00000006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-11T09:00+07:00', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('PONLEU-IDPOOR-TSK-00000006', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-11T09:00+07:00', TIMESTAMPTZ '2026-12-11T10:00+07:00'),
    ('PONLEU-MLVT-TSK-00000008', 'SUCCEEDED', 1, NULL::text, TIMESTAMPTZ '2026-12-11T19:00+07:00', TIMESTAMPTZ '2026-12-11T20:00+07:00'),
    ('PONLEU-IDPOOR-TSK-00000008', 'FAILED', 4, 'ServiceUnavailable: 503 Service Unavailable: "{"result":"UNAVAILABLE"}"', TIMESTAMPTZ '2026-12-11T19:00+07:00', TIMESTAMPTZ '2026-12-11T21:00+07:00')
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
