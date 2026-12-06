CREATE TRIGGER admin_action_audit_is_immutable
BEFORE UPDATE, DELETE ON admin_action_audit
FOR EACH ROW
CALL 'com.app.bankingapi.AuditImmutabilityH2Trigger';
