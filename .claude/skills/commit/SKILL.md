---
name: commit
description: 사용자가 “커밋해줘”처럼 로컬 Git 커밋 생성을 요청할 때 사용한다. 메시지 추천이나 변경 사항 검토만 요청한 경우에는 사용하지 않는다.
---

저장소 루트의 `.agents/skills/commit/SKILL.md`를 읽고 공통 워크플로우를 따른다.
사용자가 지정한 조건과 함께 커밋 생성을 `committer` 서브 에이전트에 맡긴다.
