WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET ECHO ON
SET FEEDBACK ON
SET SERVEROUTPUT ON
SET PAGESIZE 100
SET LINESIZE 180
SET DEFINE OFF

DECLARE
 v_count NUMBER;
 v_amount NUMBER(19,4);
 PROCEDURE assert_equal(p_name IN VARCHAR2,p_actual IN NUMBER,p_expected IN NUMBER) IS
 BEGIN
  IF p_actual IS NULL OR p_actual <> p_expected THEN
   RAISE_APPLICATION_ERROR(-20001,p_name||' failed; expected='||TO_CHAR(p_expected)||', actual='||NVL(TO_CHAR(p_actual),'NULL'));
  END IF;
  DBMS_OUTPUT.PUT_LINE('PASS: '||p_name||' = '||TO_CHAR(p_actual));
 END;
BEGIN
 -- CTE and conditional aggregation.
 WITH account_totals AS (
  SELECT account_id,
   SUM(CASE WHEN transaction_type='CREDIT' THEN amount ELSE 0 END) credits,
   SUM(CASE WHEN transaction_type='DEBIT' THEN amount ELSE 0 END) debits
  FROM qa_ledger_transaction WHERE status='POSTED' GROUP BY account_id
 )
 SELECT credits-debits INTO v_amount FROM account_totals WHERE account_id='A100';
 assert_equal('CTE account net A100',v_amount,874.5000);

 -- Analytic latest-row selection.
 SELECT COUNT(*) INTO v_count FROM (
  SELECT account_id,ROW_NUMBER() OVER (PARTITION BY account_id ORDER BY transaction_ts DESC,transaction_id DESC) rn
  FROM qa_ledger_transaction
 ) WHERE rn=1;
 assert_equal('ROW_NUMBER latest row per account',v_count,3);

 -- Analytic running balance.
 SELECT running_total INTO v_amount FROM (
  SELECT SUM(CASE WHEN transaction_type='CREDIT' THEN amount ELSE -amount END)
   OVER (PARTITION BY account_id ORDER BY transaction_ts,transaction_id ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) running_total,
   ROW_NUMBER() OVER (PARTITION BY account_id ORDER BY transaction_ts DESC,transaction_id DESC) rn
  FROM qa_ledger_transaction WHERE account_id='A100'
 ) WHERE rn=1;
 assert_equal('Analytic closing balance A100',v_amount,874.5000);

 -- Half-open timestamp window.
 SELECT COUNT(*) INTO v_count FROM qa_ledger_transaction
 WHERE transaction_ts>=TIMESTAMP '2026-12-01 00:00:00'
 AND transaction_ts<TIMESTAMP '2026-12-03 00:00:00';
 assert_equal('Half-open date window count',v_count,3);

 -- Duplicate staging refs.
 SELECT COUNT(*) INTO v_count FROM (
  SELECT bank_ref FROM qa_bank_statement GROUP BY bank_ref HAVING COUNT(*)>1
 );
 assert_equal('Duplicate bank reference groups',v_count,1);

 -- Bank-only and ledger-only anti-joins.
 SELECT COUNT(*) INTO v_count FROM qa_bank_statement b
 WHERE NOT EXISTS (SELECT 1 FROM qa_ledger_transaction l WHERE l.transaction_ref=b.bank_ref);
 assert_equal('Bank-only statement lines',v_count,1);

 SELECT COUNT(*) INTO v_count FROM qa_ledger_transaction l
 WHERE NOT EXISTS (SELECT 1 FROM qa_bank_statement b WHERE b.bank_ref=l.transaction_ref);
 assert_equal('Ledger-only transactions',v_count,1);

 -- Unique-reference amount variance.
 SELECT COUNT(*) INTO v_count FROM qa_ledger_transaction l
 JOIN qa_bank_statement b ON b.bank_ref=l.transaction_ref
 WHERE (SELECT COUNT(*) FROM qa_bank_statement bx WHERE bx.bank_ref=b.bank_ref)=1
 AND l.amount<>b.amount;
 assert_equal('Unique-reference amount mismatches',v_count,1);

 -- Oracle NUMBER(19,4) precision and grouped control total.
 SELECT amount INTO v_amount FROM qa_ledger_transaction WHERE transaction_ref='TXN-005';
 assert_equal('Four-decimal numeric precision',v_amount,75.2500);

 SELECT SUM(amount) INTO v_amount FROM qa_ledger_transaction
 WHERE currency_code='INR' AND status='POSTED';
 assert_equal('INR ledger control total',v_amount,1500.7500);
END;
/

-- MERGE only unambiguous exact matches. Duplicate and mismatched lines are excluded.
MERGE INTO qa_reconciliation_result target
USING (
 SELECT l.transaction_ref,l.amount ledger_amount,b.amount bank_amount
 FROM qa_ledger_transaction l
 JOIN qa_bank_statement b
  ON b.bank_ref=l.transaction_ref AND b.account_id=l.account_id AND b.currency_code=l.currency_code
 WHERE l.amount=b.amount
 AND (SELECT COUNT(*) FROM qa_bank_statement bx WHERE bx.bank_ref=b.bank_ref)=1
) source
ON (target.transaction_ref=source.transaction_ref)
WHEN MATCHED THEN UPDATE SET
 target.reconciliation_status='MATCHED',
 target.ledger_amount=source.ledger_amount,
 target.bank_amount=source.bank_amount,
 target.variance_amount=source.bank_amount-source.ledger_amount,
 target.checked_at=SYSTIMESTAMP
WHEN NOT MATCHED THEN INSERT
 (transaction_ref,reconciliation_status,ledger_amount,bank_amount,variance_amount)
 VALUES (source.transaction_ref,'MATCHED',source.ledger_amount,source.bank_amount,source.bank_amount-source.ledger_amount);

DECLARE
 v_count NUMBER;
 v_variance NUMBER(19,4);
BEGIN
 SELECT COUNT(*) INTO v_count FROM qa_reconciliation_result WHERE reconciliation_status='MATCHED';
 IF v_count<>2 THEN RAISE_APPLICATION_ERROR(-20002,'MERGE expected 2 matches; actual='||v_count); END IF;
 SELECT SUM(variance_amount) INTO v_variance FROM qa_reconciliation_result;
 IF v_variance<>0 THEN RAISE_APPLICATION_ERROR(-20003,'Matched rows must have zero total variance.'); END IF;
 DBMS_OUTPUT.PUT_LINE('PASS: MERGE inserted exactly two unambiguous exact matches.');
END;
/

EXPLAIN PLAN FOR
SELECT transaction_ref,amount,transaction_ts
FROM qa_ledger_transaction
WHERE account_id='A100'
AND transaction_ts>=TIMESTAMP '2026-12-01 00:00:00'
AND transaction_ts<TIMESTAMP '2027-01-01 00:00:00'
ORDER BY transaction_ts DESC;

PROMPT EXPLAIN PLAN (cost and cardinality are environment-specific):
SELECT PLAN_TABLE_OUTPUT FROM TABLE(DBMS_XPLAN.DISPLAY);
PROMPT PHASE 17 ORACLE SQL ASSERTIONS COMPLETED.
EXIT SUCCESS
