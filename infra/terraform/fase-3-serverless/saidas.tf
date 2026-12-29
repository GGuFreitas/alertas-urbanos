output "status_url" {
  value = "${aws_apigatewayv2_api.publica.api_endpoint}/status"
}

output "buckets" {
  description = "Valores de FOTOS_BUCKET, MINIATURAS_BUCKET e RELATORIOS_BUCKET na API"
  value       = { for nome, b in aws_s3_bucket.arquivos : nome => b.bucket }
}
