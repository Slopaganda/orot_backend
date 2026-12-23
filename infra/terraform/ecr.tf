## ECR
# 백엔드 이미지 참고
resource "aws_ecr_repository" "backend" {
  name = "orot-backend"

  # 이미지가 남아 있어도 destroy 할 수 있게 함 (발표 후 정리용)
  force_delete = true

  # 올릴 때 취약점 검사
  image_scanning_configuration {
    scan_on_push = true
  }
}

# 프론트 이미지 참고
resource "aws_ecr_repository" "frontend" {
  name         = "orot-frontend"
  force_delete = true

  image_scanning_configuration {
    scan_on_push = true
  }
}

## 이미지를 올릴 주소
output "ecr_urls" {
  value = {
    backend  = aws_ecr_repository.backend.repository_url
    frontend = aws_ecr_repository.frontend.repository_url
  }
}