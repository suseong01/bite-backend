---
name: create-issue
description: 요청 내용을 팀 이슈 템플릿(Feat/Fix/Chore)에 맞춰 이슈 초안으로 만들고, 사람의 허락을 받은 뒤 GitHub 이슈와 브랜치를 생성한다
---

저장소: `suseong01/bite-backend`. 이 스킬을 호출할 때 전달된 설명을 "만들 이슈에 대한 설명"으로 사용한다.

**이 스킬은 이슈와 브랜치만 만든다.** 코드 수정·커밋 금지. 허락 전에는 `gh` 쓰기 명령을 실행하지 않는다.

## 고정 설정 (오류 발생 시에만 gh로 재조회)
| 타입 | 제목 접두사 | Label | Issue Type | 브랜치 접두사 | 본문 헤더 |
|---|---|---|---|---|---|
| 새 기능 | `[FEAT]` | `🌟feat` | `Feature` | `feat` | `## 🌟 Issue : Feature` |
| 버그 수정 | `[FIX]` | `🐛fix` | `Bug` | `fix` | `## 🧨 Issue : Fix` |
| 설정·유지보수 | `[CHORE]` | `⚙️chore` | `Task` | `chore` | `## ⚙️ Issue : Chore` |

- Project(`bite-backend`): number `1` / id `PVT_kwDOFdZf3M4BvK39` / Status field `PVTSSF_lADOFdZf3M4BvK39zhtMGak` / 초기 Status `Todo`(`f75ad846`)
- Org Issue fields(`suseong01`):
    - Priority(`51037085`): `Urgent` / `High` / `Medium` / `Low`
    - Effort(`51037088`): `High` / `Medium` / `Low`

## 본문 템플릿 (고정 — 파일 읽기 불필요)
<본문 헤더>
<한 줄 요약>

### Description
<FEAT: 동작·요구사항 / FIX: 재현·원인·수정방향 / CHORE: 배경·상세내용>

### Todo
- [ ] <할 일>

---
<기타사항: API·ERD·에러로그·환경변수 등, 없으면 "없음">

## Priority / Effort 기준 (애매하면 한 단계 낮추고 근거에 "애매함" 표기)
- Priority: `Urgent`·`High`(블로커·동작 불가 버그·일정 직결) / `Medium`(이번 일정 일반 기능·설정) / `Low`(문서·오타·정리)
- Effort: `Low`(1~2파일, ~1시간) / `Medium`(여러 파일, 반나절~하루) / `High`(여러 도메인, 며칠 이상)

## 1. 초안 작성 및 허락 받기 (툴 호출 없이 바로 작성)
1. 타입(애매하면 질문), 짧은 한국어 제목(`[TYPE] 이슈이름`), 위 템플릿 본문(빈칸은 질문), Assignee(`@me`), Label, Type, Priority·Effort(각 한 줄 근거), 브랜치명(`{prefix}/#번호-{영문-소문자-하이픈}`)을 정한다.
2. 위 항목 전체를 한 번에 보여 주고 `"이대로 만들까요?"`라고 묻는다. 수정 요청 시 반영해 재확인한다.

## 2. 생성 (허락 후 — 아래 Bash 블록 1회로 실행)
URL=$(gh issue create --repo suseong01/bite-backend --title '<제목>' --label "<라벨>" --assignee @me --body-file - << 'ISSUE_BODY_EOF' | tr -d '\r'
<본문>
ISSUE_BODY_EOF
)
NUM=${URL##*/}
[ -z "$NUM" ] && { echo "ERROR: 이슈 생성 실패"; exit 1; }
echo "ISSUE: #$NUM $URL"

gh api -X PATCH "repos/suseong01/bite-backend/issues/$NUM" -f type="<Type>" || echo "WARN: type 지정 실패"

ITEM_ID=$(gh project item-add 1 --owner suseong01 --url "$URL" --format json -q .id | tr -d '\r')
gh project item-edit --id "$ITEM_ID" --project-id PVT_kwDOFdZf3M4BvK39 --field-id PVTSSF_lADOFdZf3M4BvK39zhtMGak --single-select-option-id f75ad846

gh api --method POST "repos/suseong01/bite-backend/issues/$NUM/issue-field-values" --input - << 'FIELD_JSON_EOF'
{"issue_field_values":[{"field_id":51037085,"value":"<Priority>"},{"field_id":51037088,"value":"<Effort>"}]}
FIELD_JSON_EOF

if [ -z "$(git status --porcelain)" ]; then
gh issue develop "$NUM" --repo suseong01/bite-backend --name "<prefix>/#$NUM-<영문슬러그>" --base develop --checkout
else
echo "SKIP_BRANCH: 커밋되지 않은 변경사항이 있어 브랜치를 만들지 않았습니다."
fi

- Project 권한 오류 시 `gh auth refresh -s project` 안내.
- Issue fields 오류(403/404)는 건너뛰지 말고 오류를 그대로 알린다.
- 완료 후 이슈 번호, URL, 만든 브랜치 이름을 알려 준다.
