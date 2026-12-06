CREATE TRIGGER transactions_are_immutable
BEFORE UPDATE, DELETE ON transactions
FOR EACH ROW
CALL 'com.app.bankingapi.AuditImmutabilityH2Trigger';
