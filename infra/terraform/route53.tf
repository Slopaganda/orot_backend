## Route53
# blindorot.xyz의 DNS를 관리하는 영역
resource "aws_route53_zone" "main" {
  name = "blindorot.xyz"
}

# 가비아에 입력할 네임서버 4개
output "name_servers" {
  value = aws_route53_zone.main.name_servers
}

## 도메인을 ALB에 연결
# www.blindorot.xyz
resource "aws_route53_record" "www" {
  zone_id = aws_route53_zone.main.zone_id
  name    = "www.blindorot.xyz"
  type    = "A"

  alias {
    name                   = aws_lb.main.dns_name
    zone_id                = aws_lb.main.zone_id
    evaluate_target_health = true
  }
}

# www 없는 blindorot.xyz
resource "aws_route53_record" "apex" {
  zone_id = aws_route53_zone.main.zone_id
  name    = "blindorot.xyz"
  type    = "A"

  alias {
    name                   = aws_lb.main.dns_name
    zone_id                = aws_lb.main.zone_id
    evaluate_target_health = true
  }
}

# www 없는 주소는 www 주소로 돌려보냄
resource "aws_lb_listener_rule" "apex_redirect" {
  listener_arn = aws_lb_listener.https.arn
  priority     = 5

  condition {
    host_header {
      values = ["blindorot.xyz"]
    }
  }

  action {
    type = "redirect"

    redirect {
      host        = "www.blindorot.xyz"
      status_code = "HTTP_301"
    }
  }
}