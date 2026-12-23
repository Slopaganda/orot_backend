## Terraform 설정
# 사용할 Terraform과 AWS 플러그인 버전
terraform {
  required_version = ">= 1.17"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

## AWS 연결
# 실수로 다른 계정에 만들지 않도록 허용할 계정 ID (같은 terraform.tfvars)
variable "account_id" {
  type = string
}

provider "aws" {
  region              = "ap-northeast-2"
  profile             = "orot"
  allowed_account_ids = [var.account_id]

  # 만드는 모든 자원에 붙는 꼬리표
  default_tags {
    tags = {
      Project = "orot"
    }
  }
}

## 연결 확인
# 지금 누구로 접속했는지 조회만 함 (만드는 것 없음)
data "aws_caller_identity" "current" {}