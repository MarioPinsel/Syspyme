import nodemailer from 'nodemailer';
import fs from 'fs/promises';
import path from 'path';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const outboxDir = path.join(__dirname, '../../tmp/mail');

function createTransport() {
    if (process.env.MAIL_TRANSPORT === 'smtp') {
        return nodemailer.createTransport({
            host: process.env.SMTP_HOST || '127.0.0.1',
            port: Number(process.env.SMTP_PORT || 1025),
            secure: process.env.SMTP_SECURE === 'true',
            auth: process.env.SMTP_USER
                ? { user: process.env.SMTP_USER, pass: process.env.SMTP_PASS }
                : undefined
        });
    }

    return nodemailer.createTransport({
        streamTransport: true,
        buffer: true,
        newline: 'unix'
    });
}

export async function sendMail(mailOptions) {
    const transporter = createTransport();
    const info = await transporter.sendMail(mailOptions);

    if (process.env.MAIL_TRANSPORT !== 'smtp') {
        await fs.mkdir(outboxDir, { recursive: true });
        const base = `${Date.now()}-${String(mailOptions.to).replace(/[^a-zA-Z0-9_.-]/g, '_')}`;
        if (info.message) {
            await fs.writeFile(path.join(outboxDir, `${base}.eml`), info.message);
        }
        if (mailOptions.html) {
            await fs.writeFile(path.join(outboxDir, `${base}.html`), mailOptions.html);
        }
        console.log(`[mail] Para: ${mailOptions.to} | Asunto: ${mailOptions.subject} | Guardado en ${outboxDir}`);
    }

    return info;
}

export const sendVerificationEmail = async (email, code) => {
    const logoPath = path.join(__dirname, '../assets/logo-syspyme.png');

    const mailOptions = {
        from: process.env.MAIL_FROM || 'SysPyME <no-reply@syspyme.local>',
        to: email,
        subject: '🔐 Verifica tu cuenta en SysPyME',
        html: `
    <!DOCTYPE html>
    <html lang="es">
    <head>
      <meta charset="UTF-8">
      <meta name="viewport" content="width=device-width, initial-scale=1.0">
      <title>Verificación de cuenta - SysPyME</title>
    </head>
    <body style="margin:0; padding:0; font-family:Arial, sans-serif; background-color:#f5f7fa;">

      <table align="center" width="100%" cellspacing="0" cellpadding="0" style="max-width:600px; background-color:#ffffff; border-radius:8px; margin:30px auto; padding:40px; text-align:center; box-shadow:0 2px 8px rgba(0,0,0,0.05);">
        <tr>
          <td>
            <img src="cid:logo" alt="SysPyME" width="140" style="margin-bottom:20px;">

            <h2 style="color:#0b3954; margin-bottom:10px;">¡Verifica tu cuenta!</h2>

            <p style="color:#444; font-size:15px; line-height:1.5;">
              Gracias por entrar en <b>SysPyME</b>.<br>
              Usa el siguiente código para verificar tu cuenta:
            </p>

            <div style="display:inline-block; padding:12px 30px; background-color:#00c9a7; color:#ffffff; font-size:24px; font-weight:bold; border-radius:6px; letter-spacing:2px; margin:20px 0;">
              ${code}
            </div>

            <p style="color:#777; font-size:13px; margin-top:10px;">
              Este código expirará en <b>15 minutos</b> por razones de seguridad.
            </p>

            <div style="border-top:1px solid #eee; margin-top:30px; padding-top:15px;">
              <p style="font-size:12px; color:#999; margin:0;">
                &copy; ${new Date().getFullYear()} <b>SysPyME</b>. Todos los derechos reservados.
              </p>
              <p style="font-size:10px; color:#fff; margin:0;">.</p>
            </div>
          </td>
        </tr>
      </table>

    </body>
    </html>
    `,
        attachments: [
            {
                filename: 'logo-syspyme.png',
                path: logoPath,
                cid: 'logo'
            }
        ]
    };

    await sendMail(mailOptions);
};
