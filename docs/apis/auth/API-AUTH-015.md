# API-AUTH-015 프로필 사진을 업로드·변경하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/profile-image` |
| Method | PUT |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-013](../../features/auth/FUNC-AUTH-013.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 프로필 사진을 올리거나 바꾼다. 사진의 위치 정보(EXIF)를 지운 뒤 S3에 저장하고 `member.profile_image_key`를 새 키로 바꾼다. 예전 사진이 있으면 저장 성공 후 지운다 |
| 쓰는 곳 | MY 회원 정보 수정 화면(S09)의 프로필 사진 영역 "사진 변경" |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `multipart/form-data` | O | 파일 업로드 |

## Request
### Path / Query Parameter
없음

### Body
multipart

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `file` | File | O | 1개, 10MB 이하, `image/jpeg`·`image/png`·`image/webp` (확장자와 파일 시그니처 모두 확인) | 프로필 사진 |

예시

```javascript
PUT /api/me/profile-image
Content-Type: multipart/form-data; boundary=----bite

------bite
Content-Disposition: form-data; name="file"; filename="me.jpg"
Content-Type: image/jpeg

(binary)
------bite--
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `profileImageUrl` | String | 새 사진의 전체 URL | `member.profile_image_key` → URL 변환 |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "profileImageUrl": "https://cdn.bite.example/profiles/42/5f1c2a9e.jpg"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `file` 파트가 없음, 빈 파일, 파일이 2개 이상
- `FILE_TOO_LARGE`: 10MB 초과
- `UNSUPPORTED_FILE_TYPE`: jpg, png, webp가 아님
- `EXTERNAL_API_ERROR`: S3 업로드 실패 (DB는 바꾸지 않음)
- `MEMBER_NOT_FOUND`: 없거나 탈퇴한 회원

## 비고
- 처리 순서: ① 파일 검증 → ② EXIF 제거 → ③ 새 키 `profiles/{memberId}/{uuid}.{ext}`로 S3 업로드 → ④ `member.profile_image_key` 갱신 커밋 → ⑤ 예전 키의 S3 객체 삭제.
- 키 앞에는 환경 접두사(설정값 `bite-backend.storage.s3.key-prefix`, 로컬 `local/`, 배포는 없음)를 붙이고 DB에도 붙인 키를 저장한다.
- 접두사가 설정된 환경은 그 접두사로 시작하는 객체만 지운다. 공용 더미 사진(`dummy/`)은 어느 환경에서도 지우지 않는다.
- ⑤가 실패해도 응답은 성공이다. 남은 객체 키는 로그로 남겨 정리한다.
- ④가 실패하면 ③에서 올린 새 객체를 지운다.
- 이미지 크기 조정(리사이즈)은 하지 않는다. 표시 크기는 프론트가 맞춘다.
- 사진을 통째로 바꾸는 요청이라 PUT을 쓴다. 같은 파일을 다시 보내도 새 키로 저장된다.
