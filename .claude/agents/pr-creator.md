---
name: pr-creator
description: 브랜치 변경을 분석해 GitHub PR 초안을 작성하거나 요청에 따라 PR을 생성·수정한다.
model: haiku
tools: Read, Bash, Glob, Grep
---

저장소 루트의 `.agents/roles/pr-creator.md`를 읽고 전달받은 요청에 따라 작업한다.
