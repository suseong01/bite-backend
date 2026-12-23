CREATE DATABASE IF NOT EXISTS bite DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE bite;

-- ============ 회원 ============
CREATE TABLE member (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  email         VARCHAR(255) NOT NULL,
  password_hash VARCHAR(100) NULL COMMENT 'BCrypt. 소셜 가입자는 NULL',
  nickname      VARCHAR(30)  NOT NULL,
  profile_image_key VARCHAR(300) NULL COMMENT '프로필 사진 S3 object key. NULL이면 기본 아바타. 구글 프로필 사진은 가져오지 않음',
  role          ENUM('USER','ADMIN')       NOT NULL DEFAULT 'USER',
  status        ENUM('ACTIVE','WITHDRAWN') NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  withdrawn_at  DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_member_email (email),
  UNIQUE KEY uk_member_nickname (nickname)
) ENGINE=InnoDB;

CREATE TABLE social_account (
  id               BIGINT      NOT NULL AUTO_INCREMENT,
  member_id        BIGINT      NOT NULL,
  provider         ENUM('GOOGLE') NOT NULL,
  provider_user_id VARCHAR(100) NOT NULL COMMENT '구글 sub',
  created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_social_provider_user (provider, provider_user_id),
  UNIQUE KEY uk_social_member_provider (member_id, provider),
  CONSTRAINT fk_social_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE refresh_token (
  id         BIGINT   NOT NULL AUTO_INCREMENT,
  member_id  BIGINT   NOT NULL,
  token_hash CHAR(64) NOT NULL COMMENT 'SHA-256. 토큰 원문은 저장하지 않음',
  expires_at DATETIME NOT NULL,
  revoked_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_refresh_token_hash (token_hash),
  KEY idx_refresh_member (member_id),
  CONSTRAINT fk_refresh_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE member_follow (
  follower_id  BIGINT   NOT NULL,
  following_id BIGINT   NOT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (follower_id, following_id),
  KEY idx_follow_following (following_id),
  CONSTRAINT fk_follow_follower  FOREIGN KEY (follower_id)  REFERENCES member (id),
  CONSTRAINT fk_follow_following FOREIGN KEY (following_id) REFERENCES member (id),
  CONSTRAINT ck_follow_not_self CHECK (follower_id <> following_id)
) ENGINE=InnoDB;

CREATE TABLE member_sanction (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  member_id   BIGINT       NOT NULL,
  reason      VARCHAR(300) NOT NULL,
  start_at    DATETIME     NOT NULL,
  end_at      DATETIME     NOT NULL,
  released_at DATETIME     NULL COMMENT '관리자가 중간에 해제한 시각',
  created_by  BIGINT       NOT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_sanction_member_end (member_id, end_at),
  CONSTRAINT fk_sanction_member  FOREIGN KEY (member_id)  REFERENCES member (id),
  CONSTRAINT fk_sanction_creator FOREIGN KEY (created_by) REFERENCES member (id)
) ENGINE=InnoDB;

-- ============ 카테고리 · 지역 ============
CREATE TABLE category (
  id         INT         NOT NULL AUTO_INCREMENT,
  name       VARCHAR(30) NOT NULL,
  kind       ENUM('BASE','SPECIALTY') NOT NULL,
  parent_id  INT         NULL COMMENT '특화 카테고리가 속한 기본 카테고리',
  sort_order INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_category_name (name),
  CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category (id)
) ENGINE=InnoDB;

CREATE TABLE region (
  id         INT         NOT NULL AUTO_INCREMENT,
  name       VARCHAR(30) NOT NULL,
  level      ENUM('COUNTRY','SIDO','SIGUNGU') NOT NULL COMMENT '전국 / 시도 / 시군구(시 단위, 시 아래 일반구 제외)',
  parent_id  INT         NULL,
  sort_order INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_region_parent_name (parent_id, name),
  CONSTRAINT fk_region_parent FOREIGN KEY (parent_id) REFERENCES region (id)
) ENGINE=InnoDB;
-- 시드: 전국(id=1) > 전국 17개 시도 > 시군구(시 단위). 세종특별자치시는 같은 이름의 시군구 행을 하나 둔다

-- ============ 가게 ============
CREATE TABLE store (
  id                    BIGINT       NOT NULL AUTO_INCREMENT,
  source_key            VARCHAR(50)  NOT NULL COMMENT '공공데이터 관리번호',
  name                  VARCHAR(100) NOT NULL,
  category_id           INT          NOT NULL COMMENT '기본 카테고리',
  specialty_category_id INT          NULL,
  region_id             INT          NOT NULL COMMENT '서울은 구, 그 외 시도',
  road_address          VARCHAR(255) NULL,
  jibun_address         VARCHAR(255) NULL,
  phone                 VARCHAR(30)  NULL COMMENT '공공데이터 소재지전화(선택). 카카오 값은 저장하지 않음',
  status                ENUM('OPEN','CLOSED','SUSPENDED') NOT NULL DEFAULT 'OPEN' COMMENT 'SUSPENDED=휴업(공공데이터 영업상태코드 02). 기존 DB는 ENUM 끝에 값만 추가하는 ALTER로 반영',
  closed_at             DATE         NULL COMMENT '폐업일',
  src_x                 DOUBLE       NULL COMMENT '원본 좌표 EPSG:5174',
  src_y                 DOUBLE       NULL,
  lat                   DECIMAL(10,7) NULL COMMENT '변환한 위도 WGS84',
  lng                   DECIMAL(10,7) NULL,
  geocode_status        ENUM('OK','MISSING','FAILED') NOT NULL DEFAULT 'OK',
  kakao_place_id        VARCHAR(30)  NULL,
  kakao_place_url       VARCHAR(255) NULL,
  kakao_match_status    ENUM('MATCHED','PENDING','NONE') NOT NULL DEFAULT 'NONE',
  image_url             VARCHAR(500) NULL COMMENT '한국관광공사 TourAPI 대표사진 URL(https). 기존 DB는 ALTER TABLE store ADD COLUMN image_url VARCHAR(500) NULL, ADD COLUMN image_checked_at DATETIME NULL 로 반영',
  image_checked_at      DATETIME     NULL COMMENT 'TourAPI를 정상 조회한 시각. NULL이면 상세 조회 때 조회한다',
  location_fixed_at    DATETIME     NULL COMMENT '관리자가 좌표를 직접 보정한 시각. NULL이 아니면 동기화가 lat/lng/geocode_status를 덮어쓰지 않음',
  source_modified_at    DATETIME     NULL COMMENT '공공데이터 최종수정시점(변경분 판단)',
  synced_at             DATETIME     NOT NULL COMMENT '마지막 동기화 배치 시각',
  created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_store_source_key (source_key),
  KEY idx_store_region_category (region_id, category_id, status),
  KEY idx_store_specialty (specialty_category_id, status),
  KEY idx_store_lat_lng (lat, lng),
  KEY idx_store_status (status),
  FULLTEXT KEY ft_store_name (name) WITH PARSER ngram,
  CONSTRAINT fk_store_category  FOREIGN KEY (category_id) REFERENCES category (id),
  CONSTRAINT fk_store_specialty FOREIGN KEY (specialty_category_id) REFERENCES category (id),
  CONSTRAINT fk_store_region    FOREIGN KEY (region_id) REFERENCES region (id)
) ENGINE=InnoDB;

-- 사장님 전용 계정이 생긴 뒤 사장님이 직접 등록하는 메뉴 (현재 MVP 아님, 확장 시 생성)
CREATE TABLE store_menu (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  store_id      BIGINT      NOT NULL,
  name          VARCHAR(50) NOT NULL,
  is_active     TINYINT(1)  NOT NULL DEFAULT 1,
  sort_order    INT         NOT NULL DEFAULT 0,
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_store_menu (store_id, name),
  CONSTRAINT fk_menu_store FOREIGN KEY (store_id) REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE store_award (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  store_id   BIGINT      NOT NULL,
  award_type ENUM('MICHELIN','BLUE_RIBBON') NOT NULL,
  grade      VARCHAR(30) NULL COMMENT '예: 1스타, 빕구르망, 리본 2개',
  award_year SMALLINT    NOT NULL,
  created_by BIGINT      NOT NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_store_award (store_id, award_type, award_year),
  CONSTRAINT fk_award_store   FOREIGN KEY (store_id)   REFERENCES store (id),
  CONSTRAINT fk_award_creator FOREIGN KEY (created_by) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE theme (
  id         INT         NOT NULL AUTO_INCREMENT,
  name       VARCHAR(30) NOT NULL,
  icon       VARCHAR(50) NULL,
  sort_order INT         NOT NULL DEFAULT 0,
  is_active  TINYINT(1)  NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_theme_name (name)
) ENGINE=InnoDB;

CREATE TABLE theme_store (
  theme_id   INT    NOT NULL,
  store_id   BIGINT NOT NULL,
  sort_order INT    NOT NULL DEFAULT 0,
  PRIMARY KEY (theme_id, store_id),
  KEY idx_theme_store_store (store_id),
  CONSTRAINT fk_theme_store_theme FOREIGN KEY (theme_id) REFERENCES theme (id),
  CONSTRAINT fk_theme_store_store FOREIGN KEY (store_id) REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE store_report (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  store_id    BIGINT NOT NULL,
  member_id   BIGINT NOT NULL,
  report_type ENUM('CLOSED','INFO_EDIT') NOT NULL,
  content     VARCHAR(500) NULL,
  payload     JSON   NULL COMMENT '정보 수정 제안의 필드별 제안 값(확장용, MVP는 content만 사용)',
  status      ENUM('PENDING','ACCEPTED','REJECTED') NOT NULL DEFAULT 'PENDING',
  handled_by  BIGINT NULL,
  handled_at  DATETIME NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_store_report_admin (status, report_type, created_at),
  KEY idx_store_report_dup (store_id, member_id, report_type),
  CONSTRAINT fk_sreport_store   FOREIGN KEY (store_id)   REFERENCES store (id),
  CONSTRAINT fk_sreport_member  FOREIGN KEY (member_id)  REFERENCES member (id),
  CONSTRAINT fk_sreport_handler FOREIGN KEY (handled_by) REFERENCES member (id)
) ENGINE=InnoDB;

-- ============ 저장(가고 싶은 곳) ============
CREATE TABLE wish (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  member_id    BIGINT       NOT NULL,
  store_id     BIGINT       NOT NULL,
  reason       VARCHAR(200) NULL COMMENT '저장 이유 메모',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_wish_member_store (member_id, store_id),
  KEY idx_wish_store (store_id),
  CONSTRAINT fk_wish_member FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_wish_store  FOREIGN KEY (store_id)  REFERENCES store (id)
) ENGINE=InnoDB;

-- 저장 목록 (FUNC-MYP-012). wish 전체 저장과 별개로 이름·메모를 붙여 만든 목록
CREATE TABLE wish_list (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  member_id  BIGINT       NOT NULL,
  name       VARCHAR(30)  NOT NULL,
  memo       VARCHAR(200) NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_wish_list_member_name (member_id, name),
  CONSTRAINT fk_wish_list_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

-- 목록에 담긴 저장 가게. 목록이나 wish가 지워지면 함께 지워진다
CREATE TABLE wish_list_item (
  list_id    BIGINT   NOT NULL,
  wish_id    BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (list_id, wish_id),
  KEY idx_wish_list_item_wish (wish_id),
  CONSTRAINT fk_wli_list FOREIGN KEY (list_id) REFERENCES wish_list (id) ON DELETE CASCADE,
  CONSTRAINT fk_wli_wish FOREIGN KEY (wish_id) REFERENCES wish (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE search_history (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  member_id   BIGINT       NOT NULL,
  keyword     VARCHAR(100) NOT NULL,
  searched_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_search_member_keyword (member_id, keyword),
  KEY idx_search_member_time (member_id, searched_at),
  CONSTRAINT fk_search_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE recent_view (
  member_id BIGINT   NOT NULL,
  store_id  BIGINT   NOT NULL,
  viewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (member_id, store_id),
  KEY idx_recent_member_time (member_id, viewed_at),
  CONSTRAINT fk_recent_member FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_recent_store  FOREIGN KEY (store_id)  REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE member_pin_color (
  member_id   BIGINT  NOT NULL,
  category_id INT     NOT NULL,
  color       CHAR(7) NOT NULL COMMENT '#RRGGBB',
  PRIMARY KEY (member_id, category_id),
  CONSTRAINT fk_pin_member   FOREIGN KEY (member_id)   REFERENCES member (id),
  CONSTRAINT fk_pin_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE=InnoDB;

-- ============ 리뷰 ============
CREATE TABLE review (
  id                    BIGINT       NOT NULL AUTO_INCREMENT,
  member_id             BIGINT       NOT NULL,
  store_id              BIGINT       NOT NULL,
  rating                DECIMAL(2,1) NOT NULL COMMENT '0.1 단위 1.0~5.0',
  content               VARCHAR(1000) NOT NULL COMMENT '1000자 이하(서비스에서도 검증)',
  specialty_category_id INT          NULL,
  location_verified_by  ENUM('GPS','PHOTO','EXEMPT') NOT NULL COMMENT '위치 검증 방법. GPS=현재 위치가 가게 반경(500m) 안, PHOTO=사진 촬영 위치가 반경 안, EXEMPT=좌표 없는 가게라 면제(시드 리뷰는 GPS로 입력)',
  status                ENUM('VISIBLE','HIDDEN') NOT NULL DEFAULT 'VISIBLE',
  created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_review_member_store (member_id, store_id),
  KEY idx_review_store_status_time (store_id, status, created_at),
  KEY idx_review_member_time (member_id, created_at),
  KEY idx_review_created (created_at),
  CONSTRAINT fk_review_member    FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_review_store     FOREIGN KEY (store_id)  REFERENCES store (id),
  CONSTRAINT fk_review_specialty FOREIGN KEY (specialty_category_id) REFERENCES category (id),
  CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1.0 AND 5.0)
) ENGINE=InnoDB;

CREATE TABLE review_menu (
  id        BIGINT      NOT NULL AUTO_INCREMENT,
  review_id BIGINT      NOT NULL,
  menu_name VARCHAR(50) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_review_menu_review (review_id),
  CONSTRAINT fk_rmenu_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 사진은 리뷰보다 먼저 업로드되므로 review_id는 연결 전까지 NULL
CREATE TABLE review_photo (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  review_id    BIGINT       NULL COMMENT '리뷰 등록 전 업로드 상태에서는 NULL',
  member_id    BIGINT       NOT NULL COMMENT '업로드한 회원(남의 사진 연결 방지)',
  store_id     BIGINT       NOT NULL COMMENT '이 사진을 올릴 때 선택한 가게(위치 검증 기준)',
  image_key    VARCHAR(300) NOT NULL COMMENT 'S3 object key (예: reviews/2026/12/uuid.webp). 도메인·버킷은 설정값',
  sort_order   TINYINT      NULL COMMENT '리뷰에 연결될 때 1~10',
  geo_verified TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '촬영 위치(EXIF)가 가게 반경 안이면 1. 좌표 자체는 저장하지 않음',
  taken_at     DATETIME     NULL COMMENT 'EXIF 촬영 시각(없으면 NULL)',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '업로드 시각(미연결 사진 정리 기준)',
  PRIMARY KEY (id),
  UNIQUE KEY uk_review_photo_order (review_id, sort_order),
  KEY idx_photo_cleanup (review_id, created_at),
  KEY idx_photo_member_store (member_id, store_id),
  KEY idx_photo_store_time (store_id, created_at) COMMENT '가게 상세 사진 모아 보기',
  CONSTRAINT fk_photo_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE,
  CONSTRAINT fk_photo_member FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_photo_store  FOREIGN KEY (store_id)  REFERENCES store (id),
  CONSTRAINT ck_photo_order CHECK (sort_order IS NULL OR sort_order BETWEEN 1 AND 10)
) ENGINE=InnoDB;

CREATE TABLE review_like (
  review_id  BIGINT   NOT NULL,
  member_id  BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (review_id, member_id),
  KEY idx_like_member (member_id),
  CONSTRAINT fk_like_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE,
  CONSTRAINT fk_like_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE review_report (
  id          BIGINT   NOT NULL AUTO_INCREMENT,
  review_id   BIGINT   NOT NULL,
  reporter_id BIGINT   NOT NULL,
  reason      ENUM('SPAM','ABUSE','FAKE','OTHER') NOT NULL,
  detail      VARCHAR(500) NULL,
  status      ENUM('PENDING','HIDDEN','REJECTED') NOT NULL DEFAULT 'PENDING',
  handled_by  BIGINT   NULL,
  handled_at  DATETIME NULL,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_review_reporter (review_id, reporter_id),
  KEY idx_report_status (status, created_at),
  CONSTRAINT fk_rreport_review   FOREIGN KEY (review_id)   REFERENCES review (id) ON DELETE CASCADE,
  CONSTRAINT fk_rreport_reporter FOREIGN KEY (reporter_id) REFERENCES member (id),
  CONSTRAINT fk_rreport_handler  FOREIGN KEY (handled_by)  REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE review_bookmark (
  member_id  BIGINT   NOT NULL,
  review_id  BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (member_id, review_id),
  KEY idx_bookmark_review (review_id),
  CONSTRAINT fk_bookmark_member FOREIGN KEY (member_id) REFERENCES member (id),
  CONSTRAINT fk_bookmark_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE menu_favorite (
  member_id     BIGINT   NOT NULL,
  store_menu_id BIGINT   NOT NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (member_id, store_menu_id),
  CONSTRAINT fk_fav_member FOREIGN KEY (member_id)     REFERENCES member (id),
  CONSTRAINT fk_fav_menu   FOREIGN KEY (store_menu_id) REFERENCES store_menu (id)
) ENGINE=InnoDB;

-- ============ 배치 계산 결과 (매일 새벽 전체 재계산, 원본은 건드리지 않음) ============
CREATE TABLE reviewer_stat (
  member_id       BIGINT       NOT NULL,
  review_count    INT          NOT NULL,
  avg_rating      DECIMAL(4,3) NULL,
  shrunk_avg      DECIMAL(4,3) NULL COMMENT '리뷰 수 보정한 평균 μu_prime',
  bias_offset     DECIMAL(4,3) NOT NULL DEFAULT 0 COMMENT '최종 성향 b_u(전체 평균 대비와 같은 가게 다른 사람 평균 대비 혼합), 후하면 +, 짜면 -',
  follower_count  INT          NOT NULL DEFAULT 0 COMMENT '작성 리뷰 1건 이상인 ACTIVE 팔로워만 집계',
  follower_factor DECIMAL(4,3) NOT NULL DEFAULT 1 COMMENT '1.0~1.2, 1 + 0.2 x S_f x S_n',
  discrimination  DECIMAL(4,3) NOT NULL DEFAULT 1 COMMENT '변별력 D 0.2~1.0. 늘 같은 점수만 주면 낮다',
  agreement       DECIMAL(4,3) NOT NULL DEFAULT 1 COMMENT '합의 일치 A 0.8~1.1. 비교 리뷰 5건 미만이면 1.0',
  comparable_count INT         NOT NULL DEFAULT 0 COMMENT '성향·합의 비교에 쓴 리뷰 수',
  -- 내 정보(MY) 화면용 통계 (가중치 계산에는 쓰지 않음)
  rating_dist         JSON         NULL COMMENT '0.5점 단위 8구간 개수 {"1.0-1.4":0,"1.5-1.9":1,...,"4.5-5.0":6}',
  calculated_at   DATETIME     NOT NULL,
  PRIMARY KEY (member_id),
  CONSTRAINT fk_rstat_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB;

CREATE TABLE reviewer_expertise (
  member_id     BIGINT       NOT NULL,
  category_id   INT          NOT NULL COMMENT '기본 카테고리 단위',
  review_count  INT          NOT NULL,
  weight        DECIMAL(4,3) NOT NULL COMMENT '분야 전문도 0.5~3.0',
  calculated_at DATETIME     NOT NULL,
  PRIMARY KEY (member_id, category_id),
  KEY idx_expertise_category_weight (category_id, weight),
  CONSTRAINT fk_exp_member   FOREIGN KEY (member_id)   REFERENCES member (id),
  CONSTRAINT fk_exp_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE=InnoDB;

CREATE TABLE review_weight (
  review_id       BIGINT       NOT NULL,
  adjusted_rating DECIMAL(4,3) NOT NULL COMMENT '성향 보정 별점(소수 3자리 보존, 표시는 반올림)',
  weight          DECIMAL(4,3) NOT NULL COMMENT '전문도 E x 변별력 D x 합의 A x 팔로워 F x 몰림 감쇠 B (상한 4.0)',
  burst_factor    DECIMAL(4,3) NOT NULL DEFAULT 1 COMMENT '몰림 감쇠 B 0~1.0. 같은 가게에 단기간 몰린 고득점 신규 리뷰일수록 낮다',
  calculated_at   DATETIME     NOT NULL,
  PRIMARY KEY (review_id),
  CONSTRAINT fk_rweight_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE store_score (
  store_id        BIGINT        NOT NULL,
  weighted_score  DECIMAL(4,3)  NULL COMMENT '가중 평점(베이지안). 반영 리뷰 5건 미만이면 AVG(review.rating)(보정·가중 없음). 동점 처리를 위해 3자리 저장',
  review_count    INT           NOT NULL DEFAULT 0,
  reviewer_count  INT           NOT NULL DEFAULT 0,
  weight_sum      DECIMAL(10,3) NOT NULL DEFAULT 0,
  calculated_at   DATETIME      NOT NULL,
  PRIMARY KEY (store_id),
  KEY idx_score_weighted (weighted_score),
  KEY idx_score_review_count (review_count),
  CONSTRAINT fk_score_store FOREIGN KEY (store_id) REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE store_score_history (
  store_id       BIGINT       NOT NULL,
  score_date     DATE         NOT NULL,
  weighted_score DECIMAL(4,3) NULL,
  review_count   INT          NOT NULL,
  PRIMARY KEY (store_id, score_date),
  CONSTRAINT fk_history_store FOREIGN KEY (store_id) REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE ranking (
  ranking_type   ENUM('REALTIME','TREND') NOT NULL,
  ranking_date   DATE         NOT NULL COMMENT '배치 기준일',
  region_id      INT          NOT NULL COMMENT '1=전국',
  category_id    INT          NOT NULL DEFAULT 0 COMMENT '0=전체, 그 외 기본/특화 카테고리 (0은 FK 없음)',
  rank_no        SMALLINT     NOT NULL COMMENT 'Top100이면 1~100, Top10은 10 이하로 조회',
  store_id       BIGINT       NOT NULL,
  weighted_score DECIMAL(4,3) NULL,
  review_count   INT          NOT NULL DEFAULT 0 COMMENT 'REALTIME=가게 리뷰 수, TREND=최근 7일 새 리뷰 수',
  PRIMARY KEY (ranking_type, ranking_date, region_id, category_id, rank_no),
  KEY idx_ranking_store (store_id, ranking_date),
  CONSTRAINT fk_ranking_region FOREIGN KEY (region_id) REFERENCES region (id),
  CONSTRAINT fk_ranking_store  FOREIGN KEY (store_id)  REFERENCES store (id)
) ENGINE=InnoDB;

CREATE TABLE trend_keyword (
  trend_date    DATE         NOT NULL COMMENT '배치 기준일 (최근 7일 집계)',
  region_id     INT          NOT NULL COMMENT '1=전국',
  rank_no       TINYINT      NOT NULL,
  keyword_type  ENUM('MENU','THEME') NOT NULL COMMENT 'MENU=리뷰에서 언급된 메뉴, THEME=테마(연말 모임 등)',
  keyword       VARCHAR(50)  NOT NULL COMMENT '칩에 보여 줄 문구',
  theme_id      INT          NULL COMMENT 'THEME이면 theme.id (칩 클릭 시 이동)',
  review_count  INT          NOT NULL COMMENT '최근 7일 해당 키워드가 붙은 리뷰 수',
  PRIMARY KEY (trend_date, region_id, rank_no),
  CONSTRAINT fk_trendkw_region FOREIGN KEY (region_id) REFERENCES region (id),
  CONSTRAINT fk_trendkw_theme  FOREIGN KEY (theme_id)  REFERENCES theme (id)
) ENGINE=InnoDB;

-- ============ BITE 100 선정 (연 1회, 1년 고정. 매년 정해진 날 자동 선정 + 관리자 수동 실행, 같은 연도 재선정 불가) ============
CREATE TABLE bite100_award (
  id                 BIGINT   NOT NULL AUTO_INCREMENT,
  award_year         SMALLINT NOT NULL,
  region_id          INT      NOT NULL COMMENT '1=전국',
  category_id        INT      NOT NULL DEFAULT 0 COMMENT '0=전체 (FK 없음)',
  store_id           BIGINT   NOT NULL,
  consecutive_years  TINYINT  NOT NULL DEFAULT 1 COMMENT '선정 시점에 계산해 고정',
  selected_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bite100 (award_year, region_id, category_id, store_id),
  KEY idx_bite100_store (store_id, award_year),
  CONSTRAINT fk_bite100_region FOREIGN KEY (region_id) REFERENCES region (id),
  CONSTRAINT fk_bite100_store  FOREIGN KEY (store_id)  REFERENCES store (id)
) ENGINE=InnoDB;

-- ============ 운영 ============
CREATE TABLE batch_job_history (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  job_name      VARCHAR(50)  NOT NULL COMMENT '수동 실행 가능: STORE_SYNC, REVIEWER_WEIGHT, STORE_SCORE, RANKING, BITE100 / 스케줄러 전용: PHOTO_CLEANUP, SPECIALTY_CATEGORY',
  status        ENUM('RUNNING','SUCCESS','FAILED') NOT NULL,
  triggered_by  ENUM('SCHEDULER','ADMIN') NOT NULL DEFAULT 'SCHEDULER',
  started_at    DATETIME     NOT NULL,
  finished_at   DATETIME     NULL,
  processed_cnt INT          NOT NULL DEFAULT 0,
  failed_cnt    INT          NOT NULL DEFAULT 0,
  message       VARCHAR(500) NULL,
  PRIMARY KEY (id),
  KEY idx_batch_job_time (job_name, started_at)
) ENGINE=InnoDB;
