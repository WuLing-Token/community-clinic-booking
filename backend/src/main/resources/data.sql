-- 基础种子数据。具体排班与号源由周模板批量生成，不写死日期。

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '全科', 'GP', '常见病、多发病和慢病随访', '社区门诊1楼', 10.00, 1, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'GP');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '内科', 'IM', '呼吸、消化和心血管常见病', '社区门诊2楼', 15.00, 2, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'IM');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '外科', 'SG', '外伤处理和小清创', '社区门诊2楼', 15.00, 3, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'SG');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '儿科', 'PD', '儿童呼吸道和消化道疾病', '社区门诊3楼', 10.00, 4, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'PD');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '妇科', 'GY', '妇科常见病和孕期咨询', '社区门诊3楼', 15.00, 5, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'GY');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '中医科', 'TCM', '中医内科和体质调理', '社区门诊4楼', 20.00, 6, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'TCM');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '口腔科', 'DT', '牙痛、拔牙和口腔检查', '社区门诊1楼', 25.00, 7, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'DT');

INSERT INTO department (name, code, description, location, reg_fee, sort_order, enabled)
SELECT '急诊科', 'ER', '急症分诊指引，线上不放号，请直接到诊', '急诊门口', 0.00, 8, TRUE
WHERE NOT EXISTS (SELECT 1 FROM department WHERE code = 'ER');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'admin', '$2a$10$1tB2gfxqfg0bR5v4o31oVucMWB80K5vqa2yDJJcRjQNQgJDuliODq', 'ADMIN', '系统管理员', '13800000000', 'admin@clinic.local', NULL, NULL, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'admin');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_zhang', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '张伟', '13800001001', NULL, '男', 45, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_zhang');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_li', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '李娜', '13800001002', NULL, '女', 38, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_li');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_wang', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '王强', '13800001003', NULL, '男', 41, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_wang');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_chen', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '陈静', '13800001004', NULL, '女', 36, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_chen');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_zhao', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '赵敏', '13800001005', NULL, '女', 34, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_zhao');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_zhou', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '周杰', '13800001006', NULL, '男', 47, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_zhou');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'doctor_sun', '$2a$10$9WWzXixNIHO9xysJw01LEuTKUvGItBMojdnYpwZDCDii73ne/3wDu', 'DOCTOR', '孙丽', '13800001007', NULL, '女', 33, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'doctor_sun');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'patient_wang', '$2a$10$sN1EBM7TtEnt.IJQSo.I8uHVDgCGO6wbVqEu6jAWuWsLQTHm5lprO', 'PATIENT', '王小明', '13800002001', NULL, '男', 56, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'patient_wang');

INSERT INTO sys_user (username, password, role, real_name, phone, email, sex, age, status)
SELECT 'patient_li', '$2a$10$sN1EBM7TtEnt.IJQSo.I8uHVDgCGO6wbVqEu6jAWuWsLQTHm5lprO', 'PATIENT', '李婷', '13800002002', NULL, '女', 32, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'patient_li');

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '主任医师', '全科诊疗、慢病管理', '从事社区全科十余年，擅长高血压、糖尿病随访。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_zhang' AND d.code = 'GP'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '副主任医师', '呼吸与消化', '擅长咳嗽、慢性胃炎等社区常见内科病。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_li' AND d.code = 'IM'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '主治医师', '外伤与小清创', '处理社区常见外伤、扭伤和换药。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_wang' AND d.code = 'SG'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '副主任医师', '儿童常见病', '擅长小儿发热、咳嗽和腹泻。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_chen' AND d.code = 'PD'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '主治医师', '妇科常见病', '月经不调和妇科常见病咨询。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_zhao' AND d.code = 'GY'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '主治医师', '中医调理', '失眠、脾胃不适和颈肩酸痛的中医调理。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_zhou' AND d.code = 'TCM'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO doctor (user_id, department_id, title, specialty, introduction, enabled)
SELECT u.id, d.id, '主治医师', '牙体牙髓', '牙痛、智齿和口腔检查。', TRUE
FROM sys_user u, department d
WHERE u.username = 'doctor_sun' AND d.code = 'DT'
  AND NOT EXISTS (SELECT 1 FROM doctor doc WHERE doc.user_id = u.id);

INSERT INTO visitor (user_id, name, relationship, sex, age, phone, chronic_flag, chronic_tags, chronic_note)
SELECT u.id, '王小明', '本人', '男', 56, '13800002001', TRUE, '高血压,糖尿病', '长期口服降压药和二甲双胍'
FROM sys_user u
WHERE u.username = 'patient_wang'
  AND NOT EXISTS (
    SELECT 1 FROM visitor v WHERE v.user_id = u.id AND v.name = '王小明'
  );

INSERT INTO visitor (user_id, name, relationship, sex, age, phone, chronic_flag, chronic_tags, chronic_note)
SELECT u.id, '王小宝', '子女', '男', 6, '13800002001', FALSE, NULL, NULL
FROM sys_user u
WHERE u.username = 'patient_wang'
  AND NOT EXISTS (
    SELECT 1 FROM visitor v WHERE v.user_id = u.id AND v.name = '王小宝'
  );

INSERT INTO visitor (user_id, name, relationship, sex, age, phone, chronic_flag, chronic_tags, chronic_note)
SELECT u.id, '李婷', '本人', '女', 32, '13800002002', FALSE, NULL, NULL
FROM sys_user u
WHERE u.username = 'patient_li'
  AND NOT EXISTS (
    SELECT 1 FROM visitor v WHERE v.user_id = u.id AND v.name = '李婷'
  );

INSERT INTO visitor (user_id, name, relationship, sex, age, phone, chronic_flag, chronic_tags, chronic_note)
SELECT u.id, '李秀兰', '父母', '女', 60, '13800002003', TRUE, '高血压', '社区慢病随访对象'
FROM sys_user u
WHERE u.username = 'patient_li'
  AND NOT EXISTS (
    SELECT 1 FROM visitor v WHERE v.user_id = u.id AND v.name = '李秀兰'
  );

INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 6, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 6 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 6, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 6 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_li'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_li'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_li'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_li'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_li'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_wang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_wang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_wang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_wang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_wang'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_chen'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_chen'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_chen'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_chen'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_chen'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhao'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhao'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhao'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhao'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhao'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhou'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhou'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhou'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhou'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'PM', '14:00:00', '17:00:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_zhou'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'PM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 1, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_sun'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 1 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 2, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_sun'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 2 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 3, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_sun'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 3 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 4, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_sun'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 4 AND t.day_period = 'AM'
  );
INSERT INTO schedule_template (doctor_id, department_id, weekday, day_period, start_time, end_time, slot_minutes, capacity, enabled)
SELECT doc.id, doc.department_id, 5, 'AM', '08:00:00', '11:30:00', 30, 2, TRUE
FROM doctor doc JOIN sys_user u ON u.id = doc.user_id
WHERE u.username = 'doctor_sun'
  AND NOT EXISTS (
    SELECT 1 FROM schedule_template t
    WHERE t.doctor_id = doc.id AND t.weekday = 5 AND t.day_period = 'AM'
  );

INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '胸痛', d.id, 100, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医，请马上前往急诊，不要等待线上预约。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '胸痛' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '胸闷', d.id, 80, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医，请马上前往急诊。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '胸闷' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '呼吸困难', d.id, 100, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医。出现呼吸困难请立即线下就诊。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '呼吸困难' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '昏迷', d.id, 100, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '昏迷' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '大出血', d.id, 100, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '大出血' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '抽搐', d.id, 90, 'EMERGENCY', TRUE, NULL, NULL, NULL, TRUE, '急症建议立即就医。'
FROM department d
WHERE d.code = 'ER'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '抽搐' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '咳嗽', d.id, 25, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '咳嗽' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '发热', d.id, 20, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '发热' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '高血压', d.id, 30, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '高血压' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '糖尿病', d.id, 30, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '糖尿病' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '头晕', d.id, 15, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '头晕' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '腹痛', d.id, 15, 'PRIORITY', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'IM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '腹痛' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '发热', d.id, 35, 'NORMAL', FALSE, NULL, 14, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'PD'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '发热' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND 14 IS NULL OR r.max_age = 14)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '咳嗽', d.id, 30, 'NORMAL', FALSE, NULL, 14, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'PD'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '咳嗽' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND 14 IS NULL OR r.max_age = 14)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '腹泻', d.id, 30, 'NORMAL', FALSE, NULL, 14, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'PD'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '腹泻' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND 14 IS NULL OR r.max_age = 14)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '外伤', d.id, 35, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'SG'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '外伤' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '扭伤', d.id, 30, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'SG'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '扭伤' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '骨折', d.id, 40, 'PRIORITY', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'SG'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '骨折' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '月经', d.id, 30, 'NORMAL', FALSE, NULL, NULL, '女', TRUE, NULL
FROM department d
WHERE d.code = 'GY'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '月经' AND r.department_id = d.id AND (r.sex IS NULL AND '女' IS NULL OR r.sex = '女') AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '痛经', d.id, 25, 'NORMAL', FALSE, NULL, NULL, '女', TRUE, NULL
FROM department d
WHERE d.code = 'GY'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '痛经' AND r.department_id = d.id AND (r.sex IS NULL AND '女' IS NULL OR r.sex = '女') AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '牙痛', d.id, 40, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'DT'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '牙痛' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '牙龈', d.id, 30, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'DT'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '牙龈' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '失眠', d.id, 25, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'TCM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '失眠' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '脾胃', d.id, 25, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'TCM'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '脾胃' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '乏力', d.id, 15, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'GP'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '乏力' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '复诊', d.id, 20, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'GP'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '复诊' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
INSERT INTO triage_rule (keyword, department_id, weight, urgency, red_flag, min_age, max_age, sex, enabled, advice)
SELECT '头痛', d.id, 15, 'NORMAL', FALSE, NULL, NULL, NULL, TRUE, NULL
FROM department d
WHERE d.code = 'GP'
  AND NOT EXISTS (
    SELECT 1 FROM triage_rule r WHERE r.keyword = '头痛' AND r.department_id = d.id AND (r.sex IS NULL AND NULL IS NULL OR r.sex = NULL) AND (r.max_age IS NULL AND NULL IS NULL OR r.max_age = NULL)
  );
