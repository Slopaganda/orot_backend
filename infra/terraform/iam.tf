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

# 프론트: ECR에서 이미지 내려받기 (읽기 전용)
resource "aws_iam_role_policy_attachment" "frontend_ecr" {
  role       = aws_iam_role.frontend.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonEC2ContainerRegistryReadOnly"
}

# 백엔드: ECR에서 이미지 내려받기 (읽기 전용)
resource "aws_iam_role_policy_attachment" "backend_ecr" {
  role       = aws_iam_role.backend.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonEC2ContainerRegistryReadOnly"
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