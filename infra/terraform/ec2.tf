## 서버 운영체제 이미지
# AWS가 관리하는 최신 Amazon Linux 2023 (x86)의 ID를 조회
data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

## 서버가 처음 켜질 때 한 번 실행하는 명령
locals {
  install_docker = <<-EOT
    #!/bin/bash
    dnf install -y docker
    systemctl enable --now docker
  EOT
}

## 백엔드 서버 (Spring Boot, Redis)
resource "aws_instance" "backend" {
  ami = data.aws_ssm_parameter.al2023.insecure_value
  instance_type = "t3.small"

  # 프라이빗에 두고, 백엔드 방화벽과 역할을 붙임
  subnet_id = aws_subnet.private_a.id
  vpc_security_group_ids = [aws_security_group.backend.id]
  iam_instance_profile = aws_iam_instance_profile.backend.name

  user_data = local.install_docker

  # 디스크 20GB, 암호화
  root_block_device {
    volume_size = 20
    volume_type = "gp3"
    encrypted = true
  }

  # 서버 정보 조회는 토큰 방식(IMDSv2)만 허용
  metadata_options {
    http_tokens = "required"
    http_put_response_hop_limit = 2
  }

  # 새 이미지가 나와도 서버를 갈아치우지 않음
  lifecycle {
    ignore_changes = [ami]
  }

  # NAT로 가는 길이 있어야 Docker를 내려받을 수 있음
  depends_on = [aws_route_table_association.private_a]

  tags = {
    Name = "orot-backend"
  }
}

## 프론트 서버 (Nginx)
resource "aws_instance" "frontend" {
  ami = data.aws_ssm_parameter.al2023.insecure_value
  instance_type = "t3.micro"

  subnet_id = aws_subnet.private_a.id
  vpc_security_group_ids = [aws_security_group.frontend.id]
  iam_instance_profile = aws_iam_instance_profile.frontend.name

  user_data = local.install_docker

  root_block_device {
    volume_size = 20
    volume_type = "gp3"
    encrypted = true
  }

  metadata_options {
    http_tokens = "required"
    http_put_response_hop_limit = 2
  }

  lifecycle {
    ignore_changes = [ami]
  }

  depends_on = [aws_route_table_association.private_a]

  tags = {
    Name = "orot-frontend"
  }
}

# 서버에 접속할 때 쓸 ID
output "instance_ids" {
  value = {
    backend = aws_instance.backend.id
    frontend = aws_instance.frontend.id
  }
}