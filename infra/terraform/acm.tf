## HTTPS 인증서
# www 주소와 www 없는 주소 둘 다 쓸 수 있게 발급
resource "aws_acm_certificate" "main" {
  domain_name               = "www.blindorot.xyz"
  subject_alternative_names = ["blindorot.xyz"]
  # DNS 기록으로 도메인 주인인지 확인
  validation_method = "DNS"

  # 바꿀 때 새 인증서를 먼저 만들고 옛것을 지움
  lifecycle {
    create_before_destroy = true
  }
}

## 주인 확인용 DNS 기록
# 도메인이 2개라 확인 기록도 2개
resource "aws_route53_record" "cert_validation" {
  for_each = {
    for option in aws_acm_certificate.main.domain_validation_options : option.domain_name => option
  }

  zone_id = aws_route53_zone.main.zone_id
  name    = each.value.resource_record_name
  type    = each.value.resource_record_type
  records = [each.value.resource_record_value]
  ttl     = 60

  allow_overwrite = true
}

## 발급이 끝날 때까지 기다림
resource "aws_acm_certificate_validation" "main" {
  certificate_arn         = aws_acm_certificate.main.arn
  validation_record_fqdns = [for record in aws_route53_record.cert_validation : record.fqdn]
}
