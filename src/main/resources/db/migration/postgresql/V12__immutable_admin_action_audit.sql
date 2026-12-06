CREATE FUNCTION reject_admin_action_audit_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Admin action audit records are immutable';
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER admin_action_audit_is_immutable
BEFORE UPDATE OR DELETE ON admin_action_audit
FOR EACH ROW
EXECUTE FUNCTION reject_admin_action_audit_mutation();
