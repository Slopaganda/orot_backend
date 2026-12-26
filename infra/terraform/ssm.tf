## 비밀 값 (실제 값은 terraform.tfvars에 적음)
# sensitive: 화면에 숨김, ephemeral: state에 저장하지 않음
variable "jwt_secret" {
  type = string
  sensitive = true
  ephemeral = true
}

variable "redis_password" {
  type = string
  sensitive = true
  ephemeral = true
}

variable "mail_username" {
  type = string
  sensitive = true
  ephemeral = true
}

variable "mail_password" {
  type = string
  sensitive = true
  ephemeral = true
}

## 보관함에 저장
# 이름 끝은 백엔드가 읽을 환경 변수 이름과 같게
resource "aws_ssm_parameter" "db_password" {
  name = "/orot/backend/SPRING_DATASOURCE_PASSWORD"
  # 암호화해서 저장
  type = "SecureString"
  # 쓰기 전용. 값을 바꿀 땐 version을 올림
  value_wo = var.db_password
  value_wo_version = 1
}

resource "aws_ssm_parameter" "jwt_secret" {
  name = "/orot/backend/JWT_SECRET"
  type = "SecureString"
  value_wo = var.jwt_secret
  value_wo_version = 1
}

resource "aws_ssm_parameter" "redis_password" {
  name = "/orot/backend/SPRING_DATA_REDIS_PASSWORD"
  type = "SecureString"
  value_wo = var.redis_password
  value_wo_version = 1
}

resource "aws_ssm_parameter" "mail_username" {
  name = "/orot/backend/SPRING_MAIL_USERNAME"
  type = "SecureString"
  value_wo = var.mail_username
  value_wo_version = 1
}

resource "aws_ssm_parameter" "mail_password" {
  name = "/orot/backend/SPRING_MAIL_PASSWORD"
  type = "SecureString"
  value_wo = var.mail_password
  value_wo_version = 1
}

## 읽기 권한
# 백엔드: 자기 경로의 값을 한꺼번에 읽기
resource "aws_iam_role_policy" "backend_params" {
  name = "orot-backend-params"
  role   = aws_iam_role.backend.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Action = "ssm:GetParametersByPath"
      Resource = [
        "arn:aws:ssm:ap-northeast-2:${data.aws_caller_identity.current.account_id}:parameter/orot/backend",
        "arn:aws:ssm:ap-northeast-2:${data.aws_caller_identity.current.account_id}:parameter/orot/backend/*",
      ]
    }]
  })
}

## 프론트: 비밀 값 읽기 금지
# (SSM 접속용 관리형 정책에 모든 값 읽기가 들어 있어서 따로 막음)
resource "aws_iam_role_policy" "frontend_deny_params" {
  name = "orot-frontend-deny-params"
  role   = aws_iam_role.frontend.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Deny"
      Action = "ssm:GetParameter*"
      Resource = [
        "arn:aws:ssm:ap-northeast-2:${data.aws_caller_identity.current.account_id}:parameter/orot/*",
      ]
    }]
  })
}

## AI(OpenAI) key
variable "llm_api_key" {
  type = string
  sensitive = true
  ephemeral = true
}

resource "aws_ssm_parameter" "llm-api-key" {
  name = "/orot/backend/LLM_API_KEY"
  type = "SecureString"
  # 키를 바꾸면 value_wo_version 숫자도 올려야 반영됨
  value_wo = var.llm_api_key
  value_wo_version = 1
}

## Grafana Cloud 전송 인증값
variable "otlp_authorization" {
  type      = string
  sensitive = true
  ephemeral = true
}

resource "aws_ssm_parameter" "otlp_authorization" {
  name = "/orot/backend/OTLP_AUTHORIZATION"
  type = "SecureString"
  # 값을 바꾸면 value_wo_version 숫자도 올려야 반영됨
  value_wo         = var.otlp_authorization
  value_wo_version = 2
}

## 소셜 로그인·사업자 확인 키
variable "app_secrets" {
  type      = map(string)
  sensitive = true
  ephemeral = true
}

resource "aws_ssm_parameter" "app_secrets" {
  # 등록할 이름 목록 (값은 terraform.tfvars)
  for_each = toset([
    "GOOGLE_CLIENT_ID",
    "GOOGLE_CLIENT_SECRET",
    "GITHUB_CLIENT_ID",
    "GITHUB_CLIENT_SECRET",
    "KAKAO_CLIENT_ID",
    "KAKAO_CLIENT_SECRET",
    "NAVER_CLIENT_ID",
    "NAVER_CLIENT_SECRET",
    "NTS_SERVICE_KEY",
  ])

  name             = "/orot/backend/${each.key}"
  type             = "SecureString"
  value_wo         = var.app_secrets[each.key]
  value_wo_version = 1
}