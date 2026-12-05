function classifyOriginalJobLogResponse(raw,reportedToolError){
 "use strict";
 if(typeof raw!=="string")return{kind:"unavailable_response",original_log_available:false,reason:"Complete string body unavailable."};
 const prefix=raw.replace(/^\uFEFF/,"").trimStart();
 if(reportedToolError||/^tool call error:/i.test(prefix))return{kind:"tool_error_text_not_a_job_log",original_log_available:false,reason:/Transport closed/.test(prefix)?"Transport closed":"Tool reported an error."};
 if(!/^\uFEFF?\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z /.test(raw))return{kind:"unrecognized_response_not_authenticated_as_job_log",original_log_available:false,reason:"No original Actions timestamped-log prefix; preserve response separately."};
 return{kind:"candidate_original_timestamped_job_log",original_log_available:true,reason:"Transport classification only. Full unmodified body save/readback and separate source/run binding are required before native analysis."};
}
