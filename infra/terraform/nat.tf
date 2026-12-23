## NAT Gateway
# NAT에 붙일 고정 공인 IP
resource "aws_eip" "nat" {
  domain = "vpc"

  tags = {
    Name = "orot-nat-eip"
  }
}

# 프라이빗 서버가 밖으로 나갈 때 거치는 출구 (퍼블릭 서브넷에 둠)
resource "aws_nat_gateway" "main" {
  allocation_id = aws_eip.nat.id
  subnet_id     = aws_subnet.public_a.id

  tags = {
    Name = "orot-nat"
  }

  # 인터넷 게이트웨이가 먼저 있어야 NAT가 인터넷에 나갈 수 있음
  depends_on = [aws_internet_gateway.main, aws_route_table_association.public_a]
}

## 프라이빗 라우팅
# 프라이빗 서브넷용 길 안내표: 바깥으로 가는 요청은 NAT로
resource "aws_route_table" "private" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main.id
  }

  tags = {
    Name = "orot-private-rt"
  }
}

# 프라이빗 서브넷 A에 안내표 연결
resource "aws_route_table_association" "private_a" {
  subnet_id      = aws_subnet.private_a.id
  route_table_id = aws_route_table.private.id
}

# 프라이빗 서브넷 C에 안내표 연결
resource "aws_route_table_association" "private_c" {
  subnet_id      = aws_subnet.private_c.id
  route_table_id = aws_route_table.private.id
}