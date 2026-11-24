import fs from "fs";
import { fileURLToPath } from "url";
import crypto from "crypto";

const logoPath = fileURLToPath(new URL("../assets/logo-syspyme.png", import.meta.url));
const imageBuffer = fs.readFileSync(logoPath);
const hash = crypto.createHash("sha256").update(imageBuffer).digest("hex");
export const getFirmaDigital = () => hash;
