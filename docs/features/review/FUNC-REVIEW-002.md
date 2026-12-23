# FUNC-REVIEW-002 리뷰 사진 업로드

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 리뷰에 붙일 사진(한 번에 1~10장, 장당 10MB 이하, jpg·png·webp)을 리뷰 등록 전에 먼저 서버로 올린다. 서버는 EXIF 촬영 위치로 가게 반경 안인지 판정해 결과(geo_verified)와 촬영 시각만 남기고, 위치 정보를 지운 파일을 S3에 저장한 뒤 photoId를 돌려준다. |
| 연결 API | [API-REVIEW-001](../../apis/review/API-REVIEW-001.md) |

## 실행 조건
- 시작 조건: 회원이 리뷰 작성·수정 화면(S08)에서 사진을 고른다.
- 업무 입력: storeId, files(multipart)
- 선행 조건: 로그인·제재 아님. 가게가 영업 중(휴업 포함).
- 종료 조건: 사진마다 review_photo(review_id NULL)가 생기고 {photoId, url, geoVerified, takenAt} 목록을 반환한다.

## 기본 처리 흐름
1. 파일 개수(1~10)·형식·크기를 검증한다.
2. 가게 존재·영업 상태를 확인한다.
3. 파일마다 EXIF GPS·촬영 시각을 읽고, 가게 좌표가 있으면 Haversine 거리로 반경(500m) 안인지 판정한다.
4. EXIF를 모두 지운 파일을 S3 `reviews/{yyyy}/{MM}/{uuid}.{ext}`에 올린다.
5. review_photo(member_id, store_id, image_key, geo_verified, taken_at, review_id NULL)를 저장한다.
6. 하나라도 실패하면 전체 실패로 보고 이미 올린 S3 객체를 지운다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| storeId·files 누락 | 업로드하지 않음 | INVALID_INPUT |
| 11장 이상 | 업로드하지 않음 | PHOTO_LIMIT_EXCEEDED |
| 10MB 초과 파일 | 업로드하지 않음 | FILE_TOO_LARGE |
| 허용하지 않는 형식 | 업로드하지 않음 | UNSUPPORTED_FILE_TYPE |
| 없는 가게 / 폐업 가게 | 업로드하지 않음 | STORE_NOT_FOUND / STORE_CLOSED |
| EXIF 없음(메신저로 받은 사진 등) | 업로드는 성공, geo_verified=0 | - |
| 가게 좌표 없음 | 업로드는 성공, geo_verified=0(리뷰는 면제로 통과) | - |
| 제재 중인 회원 | 업로드하지 않음 | MEMBER_SANCTIONED |

## 데이터 및 상태 처리
- 생성: review_photo(review_id NULL, member_id, store_id, image_key, sort_order NULL, geo_verified 0/1, taken_at)
- 저장: S3 객체(EXIF 제거본). GPS 좌표는 어디에도 저장하지 않는다.
- 정리: review_id가 NULL이고 24시간 지난 사진은 배치(`PHOTO_CLEANUP`)가 S3 객체부터 지우고 행을 지운다. 매일 02:00 예약 배치의 마지막에 앞 단계의 성공 여부와 상관없이 실행하고, S3 삭제에 실패한 사진은 행을 남겨 다음 배치에서 다시 시도한다.

## 권한 및 UI 처리
- 회원만 실행한다. 올린 사진은 본인이 같은 가게 리뷰에만 쓸 수 있다(다르면 리뷰 작성 시 PHOTO_NOT_FOUND).
- 화면은 사진마다 geoVerified 결과를 위치 아이콘으로 보여 줘 "사진으로 위치 인증 가능" 여부를 알린다.
- 원본 업로드를 안내한다(브라우저 압축 시 EXIF 소실).

## 연관 기능
- 후행: [FUNC-REVIEW-001](FUNC-REVIEW-001.md) 리뷰 작성, [FUNC-REVIEW-003](FUNC-REVIEW-003.md) 리뷰 수정, [FUNC-REVIEW-011](FUNC-REVIEW-011.md) 방문 위치 인증(PHOTO 판정)
- 결합 API: [API-REVIEW-001](../../apis/review/API-REVIEW-001.md) (POST /api/review-photos)
- 다른 기능의 책임:
  - 리뷰당 10장 제한은 리뷰 작성·수정이 photoIds 개수와 DB 제약으로 막는다.
  - 미연결 사진 정리는 배치가 맡는다.

## 수용 기준
- AC-REVIEW-002-01: 10MB 초과는 FILE_TOO_LARGE, gif 등은 UNSUPPORTED_FILE_TYPE, 11장은 PHOTO_LIMIT_EXCEEDED다.
- AC-REVIEW-002-02: S3에 저장된 파일에 EXIF GPS가 남아 있지 않다.
- AC-REVIEW-002-03: 반경 안에서 찍은 사진은 geoVerified=true, EXIF 없는 사진은 false다.
- AC-REVIEW-002-04: 여러 장 중 하나가 실패하면 행도 S3 객체도 남지 않는다.
- AC-REVIEW-002-05: 리뷰에 연결되지 않은 사진은 24시간 뒤 배치로 지워진다.

## 제외 범위
- 이미지 리사이즈·편집·썸네일 생성
- presigned URL 직접 업로드

## 비고
- 업로드는 서버 경유 multipart로 한다. EXIF 판정과 제거를 서버에서 해야 하므로 presigned URL 직접 업로드는 쓰지 않는다(기존 미확정 사항 결정).
- 사진은 업로드 시점에 가게를 고정(store_id)해 다른 가게 리뷰에 재사용하지 못하게 한다.
