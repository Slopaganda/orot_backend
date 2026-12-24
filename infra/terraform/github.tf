## Github Actions가 AWS에 접속하는 궈한 (OIDC, 액세스 키 없음)
resource "aws_iam_openid_connect_provider" "github" {
  url = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

## 배포 역할: 우리 두 저장소의 dev 브랜치에서만 사용 가능
resource "aws_iam_role" "github_deploy" {
  name = "orot-github-deploy"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Principal = { Federated = aws_iam_openid_connect_provider.github.arn }
      Action = "sts:AssumeRoleWithWebIdentity"
       Condition = {
         StringEquals = {
           "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"
           "token.actions.githubusercontent.com:sub" = [
             "repo:Slopaganda@364799296/orot_backend@1483378288:ref:refs/heads/dev",
             "repo:Slopaganda@364799296/orot_frontend@1483378741:ref:refs/heads/dev",
           ]
         }
       }
    }]
  })
}

## 역할이 할 수 있는 일: 이미지 올리기, 서버에 명령 보내기
resource "aws_iam_role_policy" "github_deploy" {
  name = "orot-github-deploy"
  role = aws_iam_role.github_deploy.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["ecr:GetAuthorizationToken", "ec2:DescribeInstances", "ssm:GetCommandInvocation"]
        Resource = "*"
      },
      {
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability",
          "ecr:BatchGetImage",
          "ecr:GetDownloadUrlForLayer",
          "ecr:InitiateLayerUpload",
          "ecr:UploadLayerPart",
          "ecr:CompleteLayerUpload",
          "ecr:PutImage",
        ]
        Resource = [aws_ecr_repository.backend.arn, aws_ecr_repository.frontend.arn]
      },
      {
        Effect = "Allow"
        Action = "ssm:SendCommand"
        Resource = [
          aws_instance.backend.arn,
          aws_instance.frontend.arn,
          "arn:aws:ssm:ap-northeast-2::document/AWS-RunShellScript",
        ]
      },
    ]
  })
}

# GitHub에 등록할 값 (계정 ID가 들어 있으니 공개하지 않기)
output "github_deploy_role_arn" {
  value = aws_iam_role.github_deploy.arn
}