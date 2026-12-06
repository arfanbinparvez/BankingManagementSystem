CREATE TRIGGER mfa_admin_audit_is_immutable
BEFORE UPDATE, DELETE ON mfa_admin_audit
FOR EACH ROW
CALL 'com.app.bankingapi.AuditImmutabilityH2Trigger';
