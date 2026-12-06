CREATE TRIGGER account_status_audit_is_immutable
BEFORE UPDATE, DELETE ON account_status_audit
FOR EACH ROW
CALL 'com.app.bankingapi.AuditImmutabilityH2Trigger';
