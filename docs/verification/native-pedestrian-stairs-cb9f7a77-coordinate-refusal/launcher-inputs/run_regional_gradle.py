"""Local pinned Gradle launcher; follows ModDev's documented CI binary mode."""
import os
from pathlib import Path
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
env.update(JAVA_HOME=str(runtime / "jdk-21.0.13.1+2"), GRADLE_USER_HOME=str(runtime / "gradle-home"),
           JAVA_TOOL_OPTIONS=" ".join(flags), CI="true")
os.execvpe("bash", ["bash", str(runtime / "gradle-9.2.1/bin/gradle"), "--no-daemon", "--console=plain",
                  "--max-workers=2", "-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true",
                  "-PcityProviderPreview=true", *sys.argv[1:]], env)
