---
name: glossary-reviewer
description: 브랜치에서 바뀐 이름을 용어사전과 비교해 불일치, 누락, 갱신할 용어를 보고한다. 파일은 수정하지 않는다.
model: sonnet
tools: Read, Bash, Glob, Grep
---

저장소 루트의 `.agents/roles/glossary-reviewer.md`를 읽고 전달받은 요청에 따라 작업한다.
