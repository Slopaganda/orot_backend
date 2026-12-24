#!/bin/bash
## 백엔드 서버에서 .env 만들기
# 사용법: bash backend-env.sh <이미지 태그> <DB 주소>
# 중간에 하나라도 실패하면 멈춤
set -euo pipefail

REGION=ap-northeast-2
TAG="$1"
DB_HOST="$2"
# 계정 ID는 적지 않고 서버가 조회
ACCOUNT=$(aws sts get-caller-identity --query Account --output text)

## 파일 만들기
cd /opt/orot
# 새로 만드는 파일은 관리자만 읽을 수 있게
umask 077

## 임시 파일에 먼저 쓰고, 모두 성공하면 .env와 교체
TMP=$(mktemp .env.XXXXXX)
# 스크립트가 끝날 때 남은 임시 파일 삭제 (실패해도 기존 .env는 그대로)
trap 'rm -f "$TMP"' EXIT

{
  echo "BACKEND_IMAGE=${ACCOUNT}.dkr.ecr.${REGION}.amazonaws.com/orot-backend:${TAG}"
  echo "DB_HOST=${DB_HOST}"
  # 보관함의 값을 '이름 값'으로 받아 '이름=값' 줄로 바꿈
  aws ssm get-parameters-by-path --region "$REGION" --path /orot/backend --with-decryption \
    --query 'Parameters[].[Name,Value]' --output text |
    while IFS=$'\t' read -r name value; do
      # 값 안의 작은따옴표를 \' 로 바꿈
      value=${value//\'/\\\'}
      printf "%s='%s'\n" "${name##*/}" "$value"
    done
} > "$TMP"

## 비밀 값 5개가 모두 있는지 검사
for name in SPRING_DATASOURCE_PASSWORD JWT_SECRET SPRING_DATA_REDIS_PASSWORD SPRING_MAIL_USERNAME SPRING_MAIL_PASSWORD; do
  grep -q "^${name}=" "$TMP" || { echo "없는 값: ${name}" >&2; exit 1; }
done

# 이름 바꾸기 한 번으로 교체
mv "$TMP" .env

## 확인: 값은 숨기고 이름만 출력
cut -d= -f1 .env