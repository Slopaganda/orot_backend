## Grafana Cloud가 CloudWatch 지표를 읽을 때 쓰는 역할
variable "grafana_account_id" {
  type = string
}

variable "grafana_external_id" {
  type = string
}

resource "aws_iam_role" "grafana_cloudwatch" {
  name = "orot-grafana-cloudwatch"

  # Grafana 계정만, 우리 External ID를 댔을 때만 이 역할을 빌릴 수 있음
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRole"
      Principal = { AWS = "arn:aws:iam::${var.grafana_account_id}:root" }
      Condition = { StringEquals = { "sts:ExternalId" = var.grafana_external_id } }
    }]
  })
}

# 지표를 읽는 권한만 줌
resource "aws_iam_role_policy" "grafana_cloudwatch" {
  name = "orot-grafana-cloudwatch-read"
  role = aws_iam_role.grafana_cloudwatch.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Action = [
        "cloudwatch:ListMetrics",
        "cloudwatch:GetMetricData",
        "cloudwatch:GetMetricStatistics",
        "cloudwatch:DescribeAlarms",
        "cloudwatch:DescribeAlarmsForMetric",
        "cloudwatch:DescribeAlarmHistory",
        "ec2:DescribeInstances",
        "ec2:DescribeRegions",
        "ec2:DescribeTags",
        "tag:GetResources"
      ]
      Resource = "*"
    }]
  })
}

output "grafana_cloudwatch_role_arn" {
  value = aws_iam_role.grafana_cloudwatch.arn
}