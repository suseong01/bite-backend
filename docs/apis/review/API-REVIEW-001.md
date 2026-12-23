# API-REVIEW-001 리뷰 사진을 먼저 업로드하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/review-photos` |
| Method | POST |
| 도메인 | REVIEW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-002](../../features/review/FUNC-REVIEW-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 리뷰에 붙일 사진을 리뷰보다 먼저 올린다. 서버가 EXIF 촬영 위치로 가게 반경(500m) 안인지 확인해 결과만 남기고, 위치 정보를 지운 파일을 S3에 저장한다 |
| 쓰는 곳 | 리뷰 작성·수정 화면의 사진 추가 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 회원만 호출 |
| Content-Type | `multipart/form-data` | O | 사진 업로드는 multipart |

## Request
### Body
Form 필드

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `storeId` | Long | O | 존재하는 영업 중(휴업 포함) 가게 | 위치 검증 기준 가게. 사진 행에 저장되어 다른 가게 리뷰에는 붙일 수 없다 |
| `files` | File[] | O | 1~10개. 장당 10MB 이하. jpg·png·webp | 사진 원본. 브라우저에서 압축하면 EXIF가 지워져 사진 위치 인증을 쓸 수 없다 |

예시

```javascript
POST /api/review-photos
Content-Type: multipart/form-data; boundary=----bite

storeId=1024
files=@IMG_0001.jpg
files=@IMG_0002.jpg
```

## Response
### 응답 필드
| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | 올린 사진. 요청한 `files` 순서와 같다 | `review_photo` |
| `items[].photoId` | Long | 사진 ID. 리뷰 작성·수정의 `photoIds`로 보낸다 | `review_photo.id` |
| `items[].url` | String | 설정 도메인 + S3 키로 만든 전체 URL | `review_photo.image_key` |
| `items[].geoVerified` | Boolean | 촬영 위치가 가게 반경 안이면 `true`. 위치 정보가 없거나, 반경 밖이거나, 가게 좌표가 없으면 `false` | `review_photo.geo_verified` |
| `items[].takenAt` | String \| null | EXIF 촬영 시각 ISO-8601 +09:00. 없으면 `null` | `review_photo.taken_at` |

### 예시
위치 정보가 있는 사진과 없는 사진

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "photoId": 7001,
        "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg",
        "geoVerified": true,
        "takenAt": "2026-12-06T12:31:00+09:00"
      },
      {
        "photoId": 7002,
        "url": "https://cdn.bite.example/reviews/2026/12/8b71d0aa.png",
        "geoVerified": false,
        "takenAt": null
      }
    ]
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `storeId` 누락·형식 오류, `files`가 없음
- `STORE_NOT_FOUND`: 없는 가게
- `STORE_CLOSED`: 폐업 가게(리뷰를 새로 쓸 수 없음)
- `PHOTO_LIMIT_EXCEEDED`: 한 요청에 11장 이상
- `FILE_TOO_LARGE`: 10MB 초과 파일이 있음
- `UNSUPPORTED_FILE_TYPE`: jpg·png·webp가 아닌 파일이 있음
- `MEMBER_SANCTIONED`: 제재 중인 회원

## 비고
- 처리 순서: 파일 형식·크기 검증 → EXIF에서 GPS·촬영 시각 읽기 → 가게 좌표와 Haversine 거리 계산(반경은 설정값 `bite-backend.review.geo-radius-meters`, 확정 500m) → EXIF 전체 제거 → S3 업로드(키 `reviews/{yyyy}/{MM}/{uuid}.{ext}`) → `review_photo` INSERT(`review_id` NULL, `member_id`, `store_id`, `image_key`, `geo_verified`, `taken_at`).
- 키 앞에는 환경 접두사(설정값 `bite-backend.storage.s3.key-prefix`, 로컬 `local/`, 배포는 없음)를 붙이고 DB에도 붙인 키를 저장한다.
- 접두사가 설정된 환경은 그 접두사로 시작하는 객체만 지운다. 공용 더미 사진(`dummy/`)은 어느 환경에서도 지우지 않는다.
- 한 파일이라도 실패하면 전체를 실패로 보고, 이미 올린 S3 객체는 지운다.
- GPS 좌표는 DB·S3 어디에도 저장하지 않는다(요구사항 N04).
- 리뷰에 연결되지 않은 사진은 24시간 뒤 배치가 S3 객체를 먼저 지우고 행을 지운다(ERD 6항 5-0).
- 리뷰당 사진 10장 제한은 리뷰 작성·수정에서 `photoIds` 개수로 다시 확인한다.
