# 아키텍처 규칙

모듈러 모놀리스. 배포는 Spring Boot 하나, 내부는 도메인 단위. **모듈 하나 = 도메인 하나.**
루트 패키지 `com.suseong01.bite` 아래에 `domain/<도메인>` 9개와 `global`을 둔다. 이 규칙과 다르게 해야 하면 구현 전에 사람에게 묻는다.

## 도메인 소유권 (이 데이터·기능은 어느 도메인 것인가)
새 클래스를 어디에 둘지, 데이터를 어디서 가져올지 정할 때 쓴다. 코드만 봐서는 알 수 없다.

| 도메인 | 소유 기능 | 주요 테이블 |
| --- | --- | --- |
| auth | 자체 로그인·회원가입, 구글 OAuth, JWT 발급·재발급·로그아웃, 회원 기본 정보·탈퇴 | `member`, `social_account`, `refresh_token` |
| common | 카테고리·지역·테마 마스터 데이터, S3 파일 업로드 등 도메인 공통 기능 | `category`, `region`, `theme` |
| store | 맛집 조회·검색·지도, 공공데이터 동기화, 테마별 가게, 미쉐린·블루리본 수상, 메뉴(확장), 폐업·정보수정 제보, 저장(가고 싶은 곳), 검색 기록, 최근 본 가게 | `store`, `store_menu`, `store_award`, `theme_store`, `store_report`, `wish`, `search_history`, `recent_view`, `menu_favorite` |
| review | 리뷰 작성·수정·삭제(위치 검증 포함), 리뷰 메뉴·사진, 좋아요·북마크·신고, 리뷰어 신뢰도·가중치·가게 가중 평점 집계 | `review`, `review_menu`, `review_photo`, `review_like`, `review_report`, `review_bookmark`, `reviewer_stat`, `reviewer_expertise`, `review_weight`, `store_score`, `store_score_history` |
| follow | 회원 간 팔로우·언팔로우, 팔로워·팔로잉 목록 | `member_follow` |
| ranking | 분야·지역별 실시간 랭킹, 트렌드 랭킹, 트렌드 키워드 | `ranking`, `trend_keyword` |
| award | 연 1회 BITE 100 선정 및 조회 | `bite100_award` |
| myp | 마이페이지(프로필·활동 요약·내 지도 핀 색상 설정). 핀 색상 외 데이터는 다른 도메인 Facade를 호출해 조합한다 | `member_pin_color` |
| admin | 회원 제재, 신고·제보 처리, 가게 좌표 보정·수상·테마 관리, 배치 수동 실행 및 이력 조회 | `member_sanction`, `batch_job_history` |

- `common`도 `global`이 아닌 하나의 도메인이다. 비즈니스 데이터(카테고리·지역·테마)나 API를 가지면 `common`에 두고, 순수 기술 설정·공통 응답·예외만 `global`에 둔다.

## 규칙
- **Controller**는 자기 도메인 Service만 호출한다. Mapper도, 다른 도메인 Facade도 직접 부르지 않는다.
- **다른 도메인**은 그 도메인의 `facade`(와 facade가 돌려주는 `dto`)로만 쓴다. 다른 도메인의 Service·Mapper를 직접 쓰지 않는다.
- 도메인끼리 서로 부르는 순환 참조를 만들지 않는다.
  - 기본 호출 방향: `admin` / `myp` / `ranking` / `award` → `review` → `store` / `follow` → `auth` / `common`
  - `auth`, `common`은 다른 도메인을 호출하지 않는다.
- **Facade**는 DTO를 반환한다. 업무 규칙은 Service에 두고 Facade는 전달만 한다.
- **요청·응답 DTO**를 분리하고, DTO 이름 앞에 도메인을 붙인다 (MyBatis 별칭 충돌 방지). 예: `StoreDetailResponse`, `ReviewCreateRequest`. MyBatis DB 매핑용 객체도 `dto/`에 함께 둔다(필요 시 `Row`·`Model` 등 접미사로 구분).
- **업무 규칙**(예: 본인 데이터만 조회·수정, 위치 검증, 제재 회원 제한)은 데이터를 소유한 도메인의 Service 안에 둔다.
- **MyBatis 조회 규칙**: 타 도메인 테이블에 대한 `INSERT`/`UPDATE`/`DELETE`는 금지한다(반드시 해당 도메인 Facade를 통한다). 단, 랭킹·검색·가게 상세처럼 성능상 조인이 필요한 조회(`SELECT`)에 한해 자기 도메인 XML 매퍼에서 타 도메인 테이블을 읽기 전용으로 조인할 수 있다.
- **`global`**에는 설정(Security, JWT, MyBatis, S3, Swagger)·공통 응답·공통 예외·유틸만 둔다. 업무 로직 금지. `global`은 도메인 패키지를 참조하지 않는다.
- **오래 걸리는 작업(배치)**은 API 요청 안에서 처리하지 않는다. 스케줄러 또는 관리자 수동 트리거로 비동기·배치 실행하고, 이력을 `batch_job_history`에 남긴다.
  - 구조: 실제 배치 로직은 데이터를 소유한 각 도메인의 `service/`에 두고 `facade`로 실행 메서드를 공개한다. 스케줄러·수동 실행 진입점과 `batch_job_history` 기록은 `admin`에서 담당해 순환 참조를 막는다.
  - 수동 실행 가능: `STORE_SYNC`, `REVIEWER_WEIGHT`, `STORE_SCORE`, `RANKING`, `BITE100`
  - 스케줄러 전용: `PHOTO_CLEANUP`, `SPECIALTY_CATEGORY`
  - 1회성 운영 실행(서버 실행 옵션): `SPECIALTY_BACKFILL`

## 다른 도메인의 데이터가 필요할 때
1. 필요한 기능이 제공하는 도메인의 `facade/`에 있는지 본다. 있으면 그것만 호출한다.
2. 없으면 **제공하는 도메인의 facade에 메서드를 추가**해야 한다. 추가하거나 시그니처를 바꾸기 전에 사람에게 확인받는다. 무엇을 밖에 내놓을지는 제공하는 쪽이 정한다.
3. 쓰는 쪽에서 남의 Mapper나 Service를 주입하지 않는다.

```java
// store (제공하는 쪽)
@Component
@RequiredArgsConstructor
public class StoreFacade {
	private final StoreService storeService;

	public StoreLocationDto findLocation(Long storeId) {
		return storeService.findLocation(storeId); // 존재·폐업 여부 규칙은 service 안에
	}
}

// review (쓰는 쪽)
@Service
@RequiredArgsConstructor
public class ReviewService {
	private final StoreFacade storeFacade; // 허용
	// private final StoreMapper storeMapper; // 금지
}
```

## 도메인 폴더 구조
모든 도메인이 같다. controller·service 같은 기술 역할이 아니라 **도메인으로 먼저 나눈다.** 필요한 패키지만 만든다.

```text
src/main/java/com/suseong01/bite/
├── domain/
│   └── <도메인>/
│       ├── controller/
│       ├── service/
│       ├── mapper/
│       ├── dto/
│       ├── facade/
│       └── exception/
└── global/
    ├── config/
    ├── security/
    ├── response/
    ├── exception/
    └── util/

src/main/resources/mapper/<도메인>/*.xml
```

## API 경로와 컨트롤러
- 경로는 `/api/...`로 시작한다(구글 OAuth 경로 예외). 상세 경로와 공통 규약은 `docs/apis/conventions.md` 및 각 API 명세서를 따른다.
- 컨트롤러 매핑 경로는 API 명세서 경로와 글자 그대로 같게 쓴다.
- 컨트롤러는 경로 첫 단어(또는 API 명세서에 지정된 도메인)와 같은 이름의 도메인 폴더에 둔다. 명세서 비고에 "컨트롤러는 ○○ 도메인"이 있을 때만 예외.
