## 보안 그룹
# description은 AWS가 한글을 받지 않아 영어로 적음
resource "aws_security_group" "alb" {
  name        = "orot-alb-sg"
  description = "ALB"
  vpc_id      = aws_vpc.main.id
  tags        = { Name = "orot-alb-sg" }
}

resource "aws_security_group" "frontend" {
  name        = "orot-frontend-sg"
  description = "Frontend EC2"
  vpc_id      = aws_vpc.main.id
  tags        = { Name = "orot-frontend-sg" }
}

resource "aws_security_group" "backend" {
  name        = "orot-backend-sg"
  description = "Backend EC2"
  vpc_id      = aws_vpc.main.id
  tags        = { Name = "orot-backend-sg" }
}

resource "aws_security_group" "rds" {
  name        = "orot-rds-sg"
  description = "RDS PostgreSQL"
  vpc_id      = aws_vpc.main.id
  tags        = { Name = "orot-rds-sg" }
}

## 들어오는 규칙
# ALB: 누구나 HTTP, HTTPS로 접속
resource "aws_vpc_security_group_ingress_rule" "alb_http" {
  security_group_id = aws_security_group.alb.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
}

resource "aws_vpc_security_group_ingress_rule" "alb_https" {
  security_group_id = aws_security_group.alb.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = 443
  to_port           = 443
}

# 프론트, 백엔드: ALB에서 오는 요청만
resource "aws_vpc_security_group_ingress_rule" "frontend_from_alb" {
  security_group_id            = aws_security_group.frontend.id
  referenced_security_group_id = aws_security_group.alb.id
  ip_protocol                  = "tcp"
  from_port                    = 80
  to_port                      = 80
}

resource "aws_vpc_security_group_ingress_rule" "backend_from_alb" {
  security_group_id            = aws_security_group.backend.id
  referenced_security_group_id = aws_security_group.alb.id
  ip_protocol                  = "tcp"
  from_port                    = 8080
  to_port                      = 8080
}

# DB: 백엔드에서 오는 요청만
resource "aws_vpc_security_group_ingress_rule" "rds_from_backend" {
  security_group_id            = aws_security_group.rds.id
  referenced_security_group_id = aws_security_group.backend.id
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
}

## 나가는 규칙 (-1은 모든 프로토콜)
resource "aws_vpc_security_group_egress_rule" "alb_all" {
  security_group_id = aws_security_group.alb.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}

resource "aws_vpc_security_group_egress_rule" "frontend_all" {
  security_group_id = aws_security_group.frontend.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}

resource "aws_vpc_security_group_egress_rule" "backend_all" {
  security_group_id = aws_security_group.backend.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
}