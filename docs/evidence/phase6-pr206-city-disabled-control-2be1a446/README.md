# Current-source city-disabled order control

Original job [144846976921](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47274969211/job/144846976921) completed successfully on actual PR206 merge `cb7bf5cd543d3da0e149a0a61858338d87b807ba`. Its archive, complete original log and unchanged independent comparison are retained here.

The two separate fresh city-disabled normal worlds used seed 3, the same runtime and opposite request order for 98 chunks (196 explicit FULL requests). Their recorded base-height samples and feature-pipeline inputs match. Actual complete-height block IDs and counts differ in 97 chunks, involving 60 block IDs. The unchanged verifier reproduced the entire original comparison byte for byte; all three ZIP member CRCs and the API digest also match.

This is a completed diagnostic control. The original comparison explicitly sets `city_audit_acceptance=false`; it does not pass or override the strict city-enabled audits, and it does not identify which native scheduler stage caused the block differences. No local native execution or evidence correction occurred.
