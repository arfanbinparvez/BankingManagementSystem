CREATE FUNCTION reject_mfa_admin_audit_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'MFA admin audit records are immutable';
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER mfa_admin_audit_is_immutable
BEFORE UPDATE OR DELETE ON mfa_admin_audit
FOR EACH ROW
EXECUTE FUNCTION reject_mfa_admin_audit_mutation();
