const { defineConfig } = require('@playwright/test');
const { randomBytes } = require('node:crypto');
const api = 'http://127.0.0.1:8080';
const site = 'http://127.0.0.1:5193';
const env = {
  SERVER_ADDRESS:'127.0.0.1', SERVER_PORT:'8080', JWT_SECRET:randomBytes(40).toString('hex'),
  DATABASE_URL:'jdbc:h2:mem:playwright;DB_CLOSE_DELAY=-1', DATABASE_DRIVER:'org.h2.Driver',
  DATABASE_USERNAME:'sa', DATABASE_PASSWORD:'', JPA_DIALECT:'org.hibernate.dialect.H2Dialect',
  INITIAL_ADMIN_EMAIL:'admin@example.com', INITIAL_ADMIN_PASSWORD:'E2E-isolated-account-123',
  CORS_ALLOWED_ORIGINS:site, SQL_INIT_MODE:'never', RESEND_API_KEY:'', BREVO_API_KEY:'', MAIL_FROM:''
};
module.exports = defineConfig({
  testDir:'./tests/browser',workers:1,timeout:90000,
  use:{baseURL:site,viewport:{width:1440,height:980},reducedMotion:'reduce',
    channel:process.env.CI ? undefined : 'chrome',trace:'retain-on-failure'},
  webServer:process.env.TEST_SERVERS_READY ? [] : [
    {command:'java -jar target/attendance-system-1.0.0.jar',url:api+'/actuator/health',env,timeout:160000},
    {command:'python -m http.server 5193 --bind 127.0.0.1 --directory attendance-ui',url:site}
  ]
});
