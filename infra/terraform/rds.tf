## DB 비밀번호
# 값은 terraform.tfvars에 적용 (git 제외)
variable "db_password" {
  type = string
  # 화면에 값을 숨김
  sensitive = true
  # state와 plan 파일에 저장히지 않음
  ephemeral = true
}

## DB를 둘 위치
# RDS는 서로 다른 가용 영역의 서브넷 2개가 있어야 함
resource "aws_db_subnet_group" "main" {
  name       = "orot-db-subnets"
  subnet_ids = [aws_subnet.private_a.id, aws_subnet.private_c.id]
}

## DB 설정
# 시간대를 한국으로 (저장 시각이 9시간 어긋나지 않게)
resource "aws_db_parameter_group" "main" {
  name   = "orot-postgres17"
  family = "postgres17"

  parameter {
    name  = "timezone"
    value = "Asia/Seoul"
  }
}

## DB 서버
resource "aws_db_instance" "main" {
  identifier = "orot-db"

  # 종류와 크기
  engine         = "postgres"
  engine_version = "17"
  instance_class = "db.t4g.micro"

  # 저장 공간 20GB, 암호화
  allocated_storage = 20
  storage_type      = "gp3"
  storage_encrypted = true

  # 백엔드 설정과 같은 DB 이름과 계정
  db_name  = "orot_db"
  username = "orot"
  # 쓰기 전용: state에 남지 않음. 비밀번호를 바꿀 땐 version을 올림
  password_wo         = var.db_password
  password_wo_version = 1

  # 네트워크: 프라이빗에 두고 백엔드에서만 접속
  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.rds.id]
  publicly_accessible    = false
  availability_zone      = "ap-northeast-2a"
  multi_az               = false

  parameter_group_name = aws_db_parameter_group.main.name

  # 자동 백업 1일 보관
  backup_retention_period = 1

  # 발표 후 삭제하기 쉽게 (삭제하면 데이터도 사라짐)
  skip_final_snapshot = true
  deletion_protection = false
}

# 백엔드가 접속할 DB 주소
output "db_address" {
  value = aws_db_instance.main.address
}