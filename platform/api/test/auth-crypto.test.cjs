const test = require('node:test');
const assert = require('node:assert/strict');
const { AuthService } = require('../dist/auth.service');

process.env.JWT_SECRET = 'test-only-jwt-secret-with-more-than-32-characters';
process.env.MFA_ENCRYPTION_KEY = '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef';

const service = new AuthService({});

test('JWT access and MFA-purpose tokens validate and retain purpose', () => {
  const access = service.issueToken({ id: 'user-1', email: 'user@example.com' });
  const claims = service.verifyToken(access);
  assert.equal(claims.sub, 'user-1');
  assert.equal(claims.email, 'user@example.com');
  assert.equal(claims.purpose, undefined);

  const challenge = service.issueToken({ id: 'user-1', email: 'user@example.com' }, 'mfa');
  assert.equal(service.verifyToken(challenge).purpose, 'mfa');
});

test('JWT rejects altered signature and malformed token', () => {
  const token = service.issueToken({ id: 'user-2', email: 'user@example.com' });
  const parts = token.split('.');
  parts[2] = (parts[2][0] === 'a' ? 'b' : 'a') + parts[2].slice(1);
  assert.throws(() => service.verifyToken(parts.join('.')));
  assert.throws(() => service.verifyToken('not-a-token'));
});

test('TOTP secret encryption is authenticated and round-trips', () => {
  const secret = 'JBSWY3DPEHPK3PXP';
  const encrypted = service.encryptMfaSecret(secret);
  assert.equal(service.decryptMfaSecret(encrypted), secret);
  const parts = encrypted.split('.');
  parts[1] = (parts[1][0] === 'A' ? 'B' : 'A') + parts[1].slice(1);
  const tampered = parts.join('.');
  assert.throws(() => service.decryptMfaSecret(tampered));
});

test('TOTP accepts current six-digit code and rejects invalid codes', () => {
  const secret = 'JBSWY3DPEHPK3PXP';
  const counter = Math.floor(Date.now() / 30000);
  const current = service.totp(secret, counter);
  assert.match(current, /^\\d{6}$/);
  assert.equal(service.verifyTotp(secret, current), true);
  assert.equal(service.verifyTotp(secret, 'abcdef'), false);
  assert.equal(service.verifyTotp(secret, '000000'), current === '000000');
});
