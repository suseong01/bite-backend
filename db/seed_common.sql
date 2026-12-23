-- BITE 공통 마스터 시드 데이터 (category 기본 9종, region)
-- 기준 이슈: #32 (기본 카테고리·지역), #102 (특화 카테고리)
-- 기준 문서: docs/features/common/FUNC-COMMON-001.md, FUNC-COMMON-002.md, FUNC-COMMON-003.md
--           docs/apis/common/API-COMMON-001.md, API-COMMON-002.md
-- 실행 순서: db/schema.sql 적용 후 실행 (중복 실행 가능하도록 ON DUPLICATE KEY UPDATE 사용)
-- 컨테이너의 mysql 클라이언트 기본 문자셋이 latin1이라 한글이 깨지지 않도록 접속 문자셋을 고정한다

SET NAMES utf8mb4;

USE bite;

-- ============================================================================
-- 1. category: 기본 카테고리 9종 (BASE)
-- ============================================================================

INSERT INTO category (id, name, kind, parent_id, sort_order) VALUES
  (1, '한식', 'BASE', NULL, 1),
  (2, '중식', 'BASE', NULL, 2),
  (3, '일식', 'BASE', NULL, 3),
  (4, '양식', 'BASE', NULL, 4),
  (5, '분식', 'BASE', NULL, 5),
  (6, '카페', 'BASE', NULL, 6),
  (7, '패스트푸드', 'BASE', NULL, 7),
  (8, '주점', 'BASE', NULL, 8),
  (9, '기타', 'BASE', NULL, 9)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  kind = VALUES(kind),
  parent_id = VALUES(parent_id),
  sort_order = VALUES(sort_order);

-- ============================================================================
-- 1-2. category: 특화 카테고리 7종 (SPECIALTY) - FUNC-COMMON-002
--    - 특화 하나당 한 행. parent_id 는 대표 기본이고, 추가 허용 기본은 서버 코드(CategorySpecialtyPolicy)가 정한다
--    - ID 는 AUTO_INCREMENT 에 맡기고 대표 기본은 이름으로 찾는다 (name 이 UNIQUE 라 다시 실행해도 늘지 않는다)
-- ============================================================================

INSERT INTO category (name, kind, parent_id, sort_order)
SELECT seed.name, 'SPECIALTY', base.id, seed.sort_order
FROM (
  SELECT '냉면' AS name, '한식' AS base_name, 1 AS sort_order
  UNION ALL SELECT '국밥', '한식', 2
  UNION ALL SELECT '라멘', '일식', 3
  UNION ALL SELECT '오마카세', '일식', 4
  UNION ALL SELECT '돈카츠', '일식', 5
  UNION ALL SELECT '스페셜티 커피', '카페', 6
  UNION ALL SELECT '수제버거', '패스트푸드', 7
) AS seed
JOIN category AS base ON base.name = seed.base_name AND base.kind = 'BASE'
ON DUPLICATE KEY UPDATE
  kind = 'SPECIALTY',
  parent_id = base.id,
  sort_order = seed.sort_order;

-- ============================================================================
-- 2. region: 전국(1) > 17개 시도(SIDO) > 230개 시군구(SIGUNGU, 시 단위)
--    - 시 아래 일반구(예: 수원시 장안구)는 두지 않음
--    - 세종특별자치시는 같은 이름의 SIGUNGU 행 1개를 하위에 둠
--    - 인천광역시는 2026.07 개편 기준 11개 군·구(검단·서해·영종·제물포구 포함, 중·동·서구 제외)
-- ============================================================================

INSERT INTO region (id, name, level, parent_id, sort_order) VALUES
  (1, '전국', 'COUNTRY', NULL, 1)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  level = VALUES(level),
  parent_id = VALUES(parent_id),
  sort_order = VALUES(sort_order);

INSERT INTO region (id, name, level, parent_id, sort_order) VALUES
  (2,  '강원특별자치도', 'SIDO', 1, 1),
  (3,  '경기도',       'SIDO', 1, 2),
  (4,  '경상남도',     'SIDO', 1, 3),
  (5,  '경상북도',     'SIDO', 1, 4),
  (6,  '광주광역시',   'SIDO', 1, 5),
  (7,  '대구광역시',   'SIDO', 1, 6),
  (8,  '대전광역시',   'SIDO', 1, 7),
  (9,  '부산광역시',   'SIDO', 1, 8),
  (10, '서울특별시',   'SIDO', 1, 9),
  (11, '세종특별자치시', 'SIDO', 1, 10),
  (12, '울산광역시',   'SIDO', 1, 11),
  (13, '인천광역시',   'SIDO', 1, 12),
  (14, '전라남도',     'SIDO', 1, 13),
  (15, '전북특별자치도', 'SIDO', 1, 14),
  (16, '제주특별자치도', 'SIDO', 1, 15),
  (17, '충청남도',     'SIDO', 1, 16),
  (18, '충청북도',     'SIDO', 1, 17)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  level = VALUES(level),
  parent_id = VALUES(parent_id),
  sort_order = VALUES(sort_order);

INSERT INTO region (id, name, level, parent_id, sort_order) VALUES
  -- 강원특별자치도 (parent_id = 2, 18개)
  (101, '강릉시', 'SIGUNGU', 2, 1),
  (102, '고성군', 'SIGUNGU', 2, 2),
  (103, '동해시', 'SIGUNGU', 2, 3),
  (104, '삼척시', 'SIGUNGU', 2, 4),
  (105, '속초시', 'SIGUNGU', 2, 5),
  (106, '양구군', 'SIGUNGU', 2, 6),
  (107, '양양군', 'SIGUNGU', 2, 7),
  (108, '영월군', 'SIGUNGU', 2, 8),
  (109, '원주시', 'SIGUNGU', 2, 9),
  (110, '인제군', 'SIGUNGU', 2, 10),
  (111, '정선군', 'SIGUNGU', 2, 11),
  (112, '철원군', 'SIGUNGU', 2, 12),
  (113, '춘천시', 'SIGUNGU', 2, 13),
  (114, '태백시', 'SIGUNGU', 2, 14),
  (115, '평창군', 'SIGUNGU', 2, 15),
  (116, '홍천군', 'SIGUNGU', 2, 16),
  (117, '화천군', 'SIGUNGU', 2, 17),
  (118, '횡성군', 'SIGUNGU', 2, 18),

  -- 경기도 (parent_id = 3, 31개)
  (119, '가평군',   'SIGUNGU', 3, 1),
  (120, '고양시',   'SIGUNGU', 3, 2),
  (121, '과천시',   'SIGUNGU', 3, 3),
  (122, '광명시',   'SIGUNGU', 3, 4),
  (123, '광주시',   'SIGUNGU', 3, 5),
  (124, '구리시',   'SIGUNGU', 3, 6),
  (125, '군포시',   'SIGUNGU', 3, 7),
  (126, '김포시',   'SIGUNGU', 3, 8),
  (127, '남양주시', 'SIGUNGU', 3, 9),
  (128, '동두천시', 'SIGUNGU', 3, 10),
  (129, '부천시',   'SIGUNGU', 3, 11),
  (130, '성남시',   'SIGUNGU', 3, 12),
  (131, '수원시',   'SIGUNGU', 3, 13),
  (132, '시흥시',   'SIGUNGU', 3, 14),
  (133, '안산시',   'SIGUNGU', 3, 15),
  (134, '안성시',   'SIGUNGU', 3, 16),
  (135, '안양시',   'SIGUNGU', 3, 17),
  (136, '양주시',   'SIGUNGU', 3, 18),
  (137, '양평군',   'SIGUNGU', 3, 19),
  (138, '여주시',   'SIGUNGU', 3, 20),
  (139, '연천군',   'SIGUNGU', 3, 21),
  (140, '오산시',   'SIGUNGU', 3, 22),
  (141, '용인시',   'SIGUNGU', 3, 23),
  (142, '의왕시',   'SIGUNGU', 3, 24),
  (143, '의정부시', 'SIGUNGU', 3, 25),
  (144, '이천시',   'SIGUNGU', 3, 26),
  (145, '파주시',   'SIGUNGU', 3, 27),
  (146, '평택시',   'SIGUNGU', 3, 28),
  (147, '포천시',   'SIGUNGU', 3, 29),
  (148, '하남시',   'SIGUNGU', 3, 30),
  (149, '화성시',   'SIGUNGU', 3, 31),

  -- 경상남도 (parent_id = 4, 18개)
  (150, '거제시', 'SIGUNGU', 4, 1),
  (151, '거창군', 'SIGUNGU', 4, 2),
  (152, '고성군', 'SIGUNGU', 4, 3),
  (153, '김해시', 'SIGUNGU', 4, 4),
  (154, '남해군', 'SIGUNGU', 4, 5),
  (155, '밀양시', 'SIGUNGU', 4, 6),
  (156, '사천시', 'SIGUNGU', 4, 7),
  (157, '산청군', 'SIGUNGU', 4, 8),
  (158, '양산시', 'SIGUNGU', 4, 9),
  (159, '의령군', 'SIGUNGU', 4, 10),
  (160, '진주시', 'SIGUNGU', 4, 11),
  (161, '창녕군', 'SIGUNGU', 4, 12),
  (162, '창원시', 'SIGUNGU', 4, 13),
  (163, '통영시', 'SIGUNGU', 4, 14),
  (164, '하동군', 'SIGUNGU', 4, 15),
  (165, '함안군', 'SIGUNGU', 4, 16),
  (166, '함양군', 'SIGUNGU', 4, 17),
  (167, '합천군', 'SIGUNGU', 4, 18),

  -- 경상북도 (parent_id = 5, 22개)
  (168, '경산시', 'SIGUNGU', 5, 1),
  (169, '경주시', 'SIGUNGU', 5, 2),
  (170, '고령군', 'SIGUNGU', 5, 3),
  (171, '구미시', 'SIGUNGU', 5, 4),
  (172, '김천시', 'SIGUNGU', 5, 5),
  (173, '문경시', 'SIGUNGU', 5, 6),
  (174, '봉화군', 'SIGUNGU', 5, 7),
  (175, '상주시', 'SIGUNGU', 5, 8),
  (176, '성주군', 'SIGUNGU', 5, 9),
  (177, '안동시', 'SIGUNGU', 5, 10),
  (178, '영덕군', 'SIGUNGU', 5, 11),
  (179, '영양군', 'SIGUNGU', 5, 12),
  (180, '영주시', 'SIGUNGU', 5, 13),
  (181, '영천시', 'SIGUNGU', 5, 14),
  (182, '예천군', 'SIGUNGU', 5, 15),
  (183, '울릉군', 'SIGUNGU', 5, 16),
  (184, '울진군', 'SIGUNGU', 5, 17),
  (185, '의성군', 'SIGUNGU', 5, 18),
  (186, '청도군', 'SIGUNGU', 5, 19),
  (187, '청송군', 'SIGUNGU', 5, 20),
  (188, '칠곡군', 'SIGUNGU', 5, 21),
  (189, '포항시', 'SIGUNGU', 5, 22),

  -- 광주광역시 (parent_id = 6, 5개)
  (190, '광산구', 'SIGUNGU', 6, 1),
  (191, '남구',   'SIGUNGU', 6, 2),
  (192, '동구',   'SIGUNGU', 6, 3),
  (193, '북구',   'SIGUNGU', 6, 4),
  (194, '서구',   'SIGUNGU', 6, 5),

  -- 대구광역시 (parent_id = 7, 9개)
  (195, '군위군', 'SIGUNGU', 7, 1),
  (196, '남구',   'SIGUNGU', 7, 2),
  (197, '달서구', 'SIGUNGU', 7, 3),
  (198, '달성군', 'SIGUNGU', 7, 4),
  (199, '동구',   'SIGUNGU', 7, 5),
  (200, '북구',   'SIGUNGU', 7, 6),
  (201, '서구',   'SIGUNGU', 7, 7),
  (202, '수성구', 'SIGUNGU', 7, 8),
  (203, '중구',   'SIGUNGU', 7, 9),

  -- 대전광역시 (parent_id = 8, 5개)
  (204, '대덕구', 'SIGUNGU', 8, 1),
  (205, '동구',   'SIGUNGU', 8, 2),
  (206, '서구',   'SIGUNGU', 8, 3),
  (207, '유성구', 'SIGUNGU', 8, 4),
  (208, '중구',   'SIGUNGU', 8, 5),

  -- 부산광역시 (parent_id = 9, 16개)
  (209, '강서구',   'SIGUNGU', 9, 1),
  (210, '금정구',   'SIGUNGU', 9, 2),
  (211, '기장군',   'SIGUNGU', 9, 3),
  (212, '남구',     'SIGUNGU', 9, 4),
  (213, '동구',     'SIGUNGU', 9, 5),
  (214, '동래구',   'SIGUNGU', 9, 6),
  (215, '부산진구', 'SIGUNGU', 9, 7),
  (216, '북구',     'SIGUNGU', 9, 8),
  (217, '사상구',   'SIGUNGU', 9, 9),
  (218, '사하구',   'SIGUNGU', 9, 10),
  (219, '서구',     'SIGUNGU', 9, 11),
  (220, '수영구',   'SIGUNGU', 9, 12),
  (221, '연제구',   'SIGUNGU', 9, 13),
  (222, '영도구',   'SIGUNGU', 9, 14),
  (223, '중구',     'SIGUNGU', 9, 15),
  (224, '해운대구', 'SIGUNGU', 9, 16),

  -- 서울특별시 (parent_id = 10, 25개)
  (225, '강남구',   'SIGUNGU', 10, 1),
  (226, '강동구',   'SIGUNGU', 10, 2),
  (227, '강북구',   'SIGUNGU', 10, 3),
  (228, '강서구',   'SIGUNGU', 10, 4),
  (229, '관악구',   'SIGUNGU', 10, 5),
  (230, '광진구',   'SIGUNGU', 10, 6),
  (231, '구로구',   'SIGUNGU', 10, 7),
  (232, '금천구',   'SIGUNGU', 10, 8),
  (233, '노원구',   'SIGUNGU', 10, 9),
  (234, '도봉구',   'SIGUNGU', 10, 10),
  (235, '동대문구', 'SIGUNGU', 10, 11),
  (236, '동작구',   'SIGUNGU', 10, 12),
  (237, '마포구',   'SIGUNGU', 10, 13),
  (238, '서대문구', 'SIGUNGU', 10, 14),
  (239, '서초구',   'SIGUNGU', 10, 15),
  (240, '성동구',   'SIGUNGU', 10, 16),
  (241, '성북구',   'SIGUNGU', 10, 17),
  (242, '송파구',   'SIGUNGU', 10, 18),
  (243, '양천구',   'SIGUNGU', 10, 19),
  (244, '영등포구', 'SIGUNGU', 10, 20),
  (245, '용산구',   'SIGUNGU', 10, 21),
  (246, '은평구',   'SIGUNGU', 10, 22),
  (247, '종로구',   'SIGUNGU', 10, 23),
  (248, '중구',     'SIGUNGU', 10, 24),
  (249, '중랑구',   'SIGUNGU', 10, 25),

  -- 세종특별자치시 (parent_id = 11, 1개)
  (250, '세종특별자치시', 'SIGUNGU', 11, 1),

  -- 울산광역시 (parent_id = 12, 5개)
  (251, '남구',   'SIGUNGU', 12, 1),
  (252, '동구',   'SIGUNGU', 12, 2),
  (253, '북구',   'SIGUNGU', 12, 3),
  (254, '울주군', 'SIGUNGU', 12, 4),
  (255, '중구',   'SIGUNGU', 12, 5),

  -- 인천광역시 (parent_id = 13, 11개 — 2026.07 개편 기준)
  (256, '강화군',   'SIGUNGU', 13, 1),
  (257, '검단구',   'SIGUNGU', 13, 2),
  (258, '계양구',   'SIGUNGU', 13, 3),
  (259, '남동구',   'SIGUNGU', 13, 4),
  (260, '미추홀구', 'SIGUNGU', 13, 5),
  (261, '부평구',   'SIGUNGU', 13, 6),
  (262, '서해구',   'SIGUNGU', 13, 7),
  (263, '연수구',   'SIGUNGU', 13, 8),
  (264, '영종구',   'SIGUNGU', 13, 9),
  (265, '옹진군',   'SIGUNGU', 13, 10),
  (266, '제물포구', 'SIGUNGU', 13, 11),

  -- 전라남도 (parent_id = 14, 22개)
  (267, '강진군', 'SIGUNGU', 14, 1),
  (268, '고흥군', 'SIGUNGU', 14, 2),
  (269, '곡성군', 'SIGUNGU', 14, 3),
  (270, '광양시', 'SIGUNGU', 14, 4),
  (271, '구례군', 'SIGUNGU', 14, 5),
  (272, '나주시', 'SIGUNGU', 14, 6),
  (273, '담양군', 'SIGUNGU', 14, 7),
  (274, '목포시', 'SIGUNGU', 14, 8),
  (275, '무안군', 'SIGUNGU', 14, 9),
  (276, '보성군', 'SIGUNGU', 14, 10),
  (277, '순천시', 'SIGUNGU', 14, 11),
  (278, '신안군', 'SIGUNGU', 14, 12),
  (279, '여수시', 'SIGUNGU', 14, 13),
  (280, '영광군', 'SIGUNGU', 14, 14),
  (281, '영암군', 'SIGUNGU', 14, 15),
  (282, '완도군', 'SIGUNGU', 14, 16),
  (283, '장성군', 'SIGUNGU', 14, 17),
  (284, '장흥군', 'SIGUNGU', 14, 18),
  (285, '진도군', 'SIGUNGU', 14, 19),
  (286, '함평군', 'SIGUNGU', 14, 20),
  (287, '해남군', 'SIGUNGU', 14, 21),
  (288, '화순군', 'SIGUNGU', 14, 22),

  -- 전북특별자치도 (parent_id = 15, 14개)
  (289, '고창군', 'SIGUNGU', 15, 1),
  (290, '군산시', 'SIGUNGU', 15, 2),
  (291, '김제시', 'SIGUNGU', 15, 3),
  (292, '남원시', 'SIGUNGU', 15, 4),
  (293, '무주군', 'SIGUNGU', 15, 5),
  (294, '부안군', 'SIGUNGU', 15, 6),
  (295, '순창군', 'SIGUNGU', 15, 7),
  (296, '완주군', 'SIGUNGU', 15, 8),
  (297, '익산시', 'SIGUNGU', 15, 9),
  (298, '임실군', 'SIGUNGU', 15, 10),
  (299, '장수군', 'SIGUNGU', 15, 11),
  (300, '전주시', 'SIGUNGU', 15, 12),
  (301, '정읍시', 'SIGUNGU', 15, 13),
  (302, '진안군', 'SIGUNGU', 15, 14),

  -- 제주특별자치도 (parent_id = 16, 2개)
  (303, '서귀포시', 'SIGUNGU', 16, 1),
  (304, '제주시',   'SIGUNGU', 16, 2),

  -- 충청남도 (parent_id = 17, 15개)
  (305, '계룡시', 'SIGUNGU', 17, 1),
  (306, '공주시', 'SIGUNGU', 17, 2),
  (307, '금산군', 'SIGUNGU', 17, 3),
  (308, '논산시', 'SIGUNGU', 17, 4),
  (309, '당진시', 'SIGUNGU', 17, 5),
  (310, '보령시', 'SIGUNGU', 17, 6),
  (311, '부여군', 'SIGUNGU', 17, 7),
  (312, '서산시', 'SIGUNGU', 17, 8),
  (313, '서천군', 'SIGUNGU', 17, 9),
  (314, '아산시', 'SIGUNGU', 17, 10),
  (315, '예산군', 'SIGUNGU', 17, 11),
  (316, '천안시', 'SIGUNGU', 17, 12),
  (317, '청양군', 'SIGUNGU', 17, 13),
  (318, '태안군', 'SIGUNGU', 17, 14),
  (319, '홍성군', 'SIGUNGU', 17, 15),

  -- 충청북도 (parent_id = 18, 11개)
  (320, '괴산군', 'SIGUNGU', 18, 1),
  (321, '단양군', 'SIGUNGU', 18, 2),
  (322, '보은군', 'SIGUNGU', 18, 3),
  (323, '영동군', 'SIGUNGU', 18, 4),
  (324, '옥천군', 'SIGUNGU', 18, 5),
  (325, '음성군', 'SIGUNGU', 18, 6),
  (326, '제천시', 'SIGUNGU', 18, 7),
  (327, '증평군', 'SIGUNGU', 18, 8),
  (328, '진천군', 'SIGUNGU', 18, 9),
  (329, '청주시', 'SIGUNGU', 18, 10),
  (330, '충주시', 'SIGUNGU', 18, 11)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  level = VALUES(level),
  parent_id = VALUES(parent_id),
  sort_order = VALUES(sort_order);
