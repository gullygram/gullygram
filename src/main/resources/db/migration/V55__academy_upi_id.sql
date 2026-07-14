-- UPI ID the academy's owner receives direct payments on (shown as a QR to parents).
-- Separate from bank_account_number/bank_ifsc, which is where GullyGram pays the coach out.
ALTER TABLE academies ADD COLUMN upi_id VARCHAR(80);
