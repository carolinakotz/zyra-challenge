# URLs dos apps: aparecem no final do apply e com "terraform output"
output "api_url" {
  value = heroku_app.api.web_url
}

output "web_url" {
  value = heroku_app.web.web_url
}
