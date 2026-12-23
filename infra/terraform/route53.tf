## Route53
# blindorot.xyz의 DNS를 관리하는 영역
resource "aws_route53_zone" "main" {
  name = "blindorot.xyz"
}

# 가비아에 입력할 네임서버 4개
output "name_servers" {
  value = aws_route53_zone.main.name_servers
}