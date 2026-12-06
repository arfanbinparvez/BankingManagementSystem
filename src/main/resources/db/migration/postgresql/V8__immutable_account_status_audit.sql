CREATE FUNCTION reject_account_status_audit_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Account status audit records are immutable';
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER account_status_audit_is_immutable
BEFORE UPDATE OR DELETE ON account_status_audit
FOR EACH ROW
EXECUTE FUNCTION reject_account_status_audit_mutation();
