#!/bin/bash
## OROT 서버·DB 접속 도우미
# 사용법: bash infra/scripts/orot.sh db | backend | frontend
set -euo pipefail
export AWS_PROFILE=orot AWS_REGION=ap-northeast-2

# 터미널에 남은 다른 계정의 키가 프로필보다 우선하지 않게 제거
unset AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY AWS_SESSION_TOKEN

usage() {
  echo "사용법: bash infra/scripts/orot.sh db | backend | frontend"
  exit 1
}

# 이름으로 켜져 있는 서버 ID 찾기
instance_id() {
  aws ec2 describe-instances \
    --filters Name=tag:Name,Values="orot-$1" Name=instance-state-name,Values=running \
    --query 'Reservations[0].Instances[0].InstanceId' --output text
}

target="${1:-}"
case "$target" in db | backend | frontend) ;; *) usage ;; esac

# 로그인이 만료됐으면 다시 로그인
aws sts get-caller-identity >/dev/null 2>&1 || aws login

if [ "$target" = db ]; then
  host=$(aws rds describe-db-instances --db-instance-identifier orot-db \
    --query 'DBInstances[0].Endpoint.Address' --output text)
  echo "DBeaver 접속: localhost / 15432 / orot_db / orot (이 창을 닫지 마세요)"
  aws ssm start-session --target "$(instance_id backend)" \
    --document-name AWS-StartPortForwardingSessionToRemoteHost \
    --parameters "{\"host\":[\"$host\"],\"portNumber\":[\"5432\"],\"localPortNumber\":[\"15432\"]}"
else
  aws ssm start-session --target "$(instance_id "$target")"
fi