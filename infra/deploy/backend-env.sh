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

{
  echo "BACKEND_IMAGE=${ACCOUNT}.dkr.ecr.${REGION}.amazonaws.com/orot-backend:${TAG}"
  echo "DB_HOST=${DB_HOST}"
  # 보관함의 값을 '이름 값'으로 받아 '이름=값' 줄로 바꿈
  aws ssm get-parameters-by-path --region "$REGION" --path /orot/backend --with-decryption \
    --query 'Parameters[].[Name,Value]' --output text |
    while IFS=$'\t' read -r name value; do
      printf "%s='%s'\n" "${name##*/}" "$value"
    done
} > .env

## 확인: 값은 숨기고 이름만 출력
cut -d= -f1 .env