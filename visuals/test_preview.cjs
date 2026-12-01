// Exercise the actual editor's profile validation without a DOM or dependencies.
"use strict";
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const html = fs.readFileSync(path.join(__dirname, "appearance-studio.html"), "utf8");
const profile = html.split('<script id="sans-profile" type="application/json">')[1].split("</script>")[0];
const script = html.split("<script>")[1].split("</script>")[0];
new vm.Script(script); // syntax check of the complete browser script
const validation = script.split("let current=")[0];
assert(validation.includes("function validated(obj)"), "Editor validation not found");
const checks = `
 const classic=makePreset("classic");
 assert.equal(validated(classic).preset,"classic");
 const crimson=makePreset("crimson");
 assert.equal(validated(crimson).preset,"crimson");
 crimson.palette.eye="#ff001a";
 assert.equal(validated(crimson).palette.eye,"#FF001A");
 assert.equal(validated(crimson).preset,"custom");
 assert.equal(validated({...classic,intensity:0.1}).preset,"custom");
 for(const bad of [
  null, {}, {...classic,schema:2}, {...classic,power:"other"},
  {...classic,intensity:NaN}, {...classic,intensity:Infinity},
  {...classic,intensity:0}, {...classic,intensity:1.1}, {...classic,intensity:"0.8"},
  {...classic,palette:{...classic.palette,eye:"red"}},
  {...classic,palette:{...classic.palette,extra:"#123456"}},
  {...classic,palette:{...classic.palette,eye:undefined}}
 ])assert.throws(()=>validated(bad));
 // Preset names are recomputed instead of trusting imported labels.
 assert.equal(validated({...classic,preset:"unknown"}).preset,"classic");
`;
vm.runInNewContext(validation + "\n" + checks, {
  document:{getElementById:()=>({textContent:profile})},
  assert
});
console.log("PASS: editor script syntax, preset resolution, custom colors, malformed profile rejection.");
