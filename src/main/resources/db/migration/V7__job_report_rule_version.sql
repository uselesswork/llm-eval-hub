-- 历史报告版本未知，保留 NULL；不推断或回填。
ALTER TABLE job_report_imports ADD COLUMN rule_version VARCHAR(128) NULL;
