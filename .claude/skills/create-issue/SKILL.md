---
name: create-issue
description: 요청 내용을 팀 이슈 템플릿(Feat/Fix/Chore)에 맞춰 이슈 초안으로 만들고, 사람의 허락을 받은 뒤 GitHub 이슈와 브랜치를 생성한다
disable-model-invocation: true
argument-hint: "[만들 이슈에 대한 설명]"
---

이 스킬의 실제 지침은 `.agents/skills/create-issue/SKILL.md`에 있다 (다른 에이전트와 공유하는 원본). 그 파일을 읽고 그대로 따르되, 전달된 인자를 그 문서의 "만들 이슈에 대한 설명"으로 사용한다.

인자: `$ARGUMENTS`
