const fs = require("fs");
const path = require("path");
const { withAndroidManifest, withDangerousMod } = require("expo/config-plugins");

const DEFAULT_CA = path.resolve(__dirname, "../../../infra/secrets/bank-backend/ca_cert");

const networkSecurityConfig = (cleartext) => `<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
  <base-config cleartextTrafficPermitted="${cleartext}">
    <trust-anchors>
      <certificates src="system" />
      <certificates src="@raw/local_ca" />
    </trust-anchors>
  </base-config>
</network-security-config>
`;

function writeConfig(dir, cleartext) {
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, "network_security_config.xml"), networkSecurityConfig(cleartext));
}

function withLocalCa(config) {
  const caPath = process.env.LOCAL_CA_PATH || DEFAULT_CA;
  if (!fs.existsSync(caPath)) {
    console.warn(`[withLocalCa] CA nije pronađen (${caPath}); aplikacija neće verovati lokalnim sertifikatima.`);
    return config;
  }

  config = withDangerousMod(config, [
    "android",
    async (cfg) => {
      const src = path.join(cfg.modRequest.platformProjectRoot, "app/src");
      fs.mkdirSync(path.join(src, "main/res/raw"), { recursive: true });
      fs.copyFileSync(caPath, path.join(src, "main/res/raw/local_ca.pem"));
      writeConfig(path.join(src, "main/res/xml"), false);
      writeConfig(path.join(src, "debug/res/xml"), true);
      return cfg;
    },
  ]);

  return withAndroidManifest(config, (cfg) => {
    cfg.modResults.manifest.application[0].$["android:networkSecurityConfig"] = "@xml/network_security_config";
    return cfg;
  });
}

module.exports = withLocalCa;
