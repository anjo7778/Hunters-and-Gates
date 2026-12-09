"""Local pinned Gradle launcher; follows ModDev's documented CI binary mode."""
import os
from pathlib import Path
import shlex
import sys
from urllib.parse import urlparse

runtime = Path(__file__).resolve().parent
proxy = urlparse(os.environ.get("HTTPS_PROXY", ""))
flags = ["-XX:ActiveProcessorCount=2", "-Djava.net.preferIPv4Stack=true",
         "-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"]
if proxy.hostname and proxy.port:
    for scheme in ("http", "https"):
        flags.extend((f"-D{scheme}.proxyHost={proxy.hostname}", f"-D{scheme}.proxyPort={proxy.port}"))
env = os.environ.copy()
# The restored executor's inherited GRADLE_OPTS names an unreachable old
# proxy. Keep the supplied HTTPS_PROXY transport for Gradle as for Java and
# Python; retain every unrelated inherited option and all TLS verification.
gradle_options = [option for option in shlex.split(env.get("GRADLE_OPTS", ""))
                  if not option.startswith(("-Dhttp.proxyHost=", "-Dhttp.proxyPort=",
                                            "-Dhttps.proxyHost=", "-Dhttps.proxyPort="))]
gradle_options.extend(option for option in flags if option.startswith(("-Dhttp.", "-Dhttps.")))
env["GRADLE_OPTS"] = shlex.join(gradle_options)
env.update(JAVA_HOME=str(runtime / "jdk-21.0.13.1+2"), GRADLE_USER_HOME=str(runtime / "gradle-home"),
           JAVA_TOOL_OPTIONS=" ".join(flags), CI="true")
os.execvpe("bash", ["bash", str(runtime / "gradle-9.2.1/bin/gradle"), "--no-daemon", "--console=plain",
                  "--max-workers=2", "-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true",
                  "-PcityProviderPreview=true", *sys.argv[1:]], env)
