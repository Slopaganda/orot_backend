## EC2 역할
# 여러 번 쓰는 값: "EC2 서버가 이 역할을 쓸 수 있다"는 규칙
locals {
  ec2_assume_role = jsonencode({
    # IAM 정책 문법의 버전 (바꾸지 않음)
    Version = "2012-10-17"
    Statement = [{
      # 허용한다
      Effect = "Allow"
      # 누구에게: EC2 서비스
      Principal = { Service = "ec2.amazonaws.com" }
      # 무엇을: 이 역할을 가져다 쓰기
      Action = "sts:AssumeRole"
    }]
  })
}

# 프론트 EC2의 역할
resource "aws_iam_role" "frontend" {
  name               = "orot-frontend-role"
  assume_role_policy = local.ec2_assume_role
}

# 백엔드 EC2의 역할 (나중에 백엔드만 필요한 권한을 더할 수 있게 분리)
resource "aws_iam_role" "backend" {
  name               = "orot-backend-role"
  assume_role_policy = local.ec2_assume_role
}

## 권한 붙이기
# 프론트: SSM으로 접속받기 (SSH 포트를 열지 않음)
resource "aws_iam_role_policy_attachment" "frontend_ssm" {
  role       = aws_iam_role.frontend.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# 백엔드: SSM으로 접속받기
resource "aws_iam_role_policy_attachment" "backend_ssm" {
  role       = aws_iam_role.backend.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# 프론트: 프론트 저장소의 이미지만 내려받기
resource "aws_iam_role_policy" "frontend_ecr" {
  name = "orot-frontend-ecr-pull"
  role = aws_iam_role.frontend.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        # ECR 로그인 토큰 받기 (저장소를 지정할 수 없는 작업)
        Effect   = "Allow"
        Action   = "ecr:GetAuthorizationToken"
        Resource = "*"
      },
      {
        # 이미지 내려받기 (지정한 저장소만)
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability",
          "ecr:GetDownloadUrlForLayer",
          "ecr:BatchGetImage",
        ]
        Resource = aws_ecr_repository.frontend.arn
      },
    ]
  })
}

# 백엔드: 백엔드 저장소의 이미지만 내려받기
resource "aws_iam_role_policy" "backend_ecr" {
  name = "orot-backend-ecr-pull"
  role = aws_iam_role.backend.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = "ecr:GetAuthorizationToken"
        Resource = "*"
      },
      {
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability",
          "ecr:GetDownloadUrlForLayer",
          "ecr:BatchGetImage",
        ]
        Resource = aws_ecr_repository.backend.arn
      },
    ]
  })
}

## 역할을 EC2에 끼우는 틀
# EC2에는 역할을 직접 못 붙이고 instance profile을 거쳐 붙임
resource "aws_iam_instance_profile" "frontend" {
  name = "orot-frontend-profile"
  role = aws_iam_role.frontend.name
}

# 백엔드용
resource "aws_iam_instance_profile" "backend" {
  name = "orot-backend-profile"
  role = aws_iam_role.backend.name
}