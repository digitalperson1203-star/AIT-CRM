# AIT World Automation • Franchise enquiries

Open **Open CRM.cmd** on Windows and choose **Explore demo**. The local URL is http://127.0.0.1:8766/. Use fictional information only. The original sales project files, archive and offline HTML are legacy versions. The new app keeps prospects separate from product data and blocks the previous deal endpoints.

## Daily use

1. Choose **Add prospect**. Record the person's name, Indian mobile, preferred district, lead source, background, approximate investment, owner and the next call. Use the same record for repeated enquiries. Record WhatsApp permission only if given.
2. Use **Today** to work through outstanding calls. Use the phone shortcut on supported devices, then record the outcome and next reminder. **Follow-ups** offers optional browser notifications while the tab is open. All reminders are IST. Refresh to see changes from colleagues. These are local browser reminders, not an SMS or background delivery service.
3. Managers can open **Media library** and upload approved JPEG, PNG or PDF files up to 5 MB each. Choose **Share** next to a file, pick a prospect, review the text and select WhatsApp Business from the device share menu where supported. Confirm the intended chat. Desktop users can copy an image or download and manually attach a file. A WhatsApp chat link opens text only. No API or automated sending is required.
4. **Record draft** and **Log as sent** are separate. The latter is manual staff confirmation. Use History for notes and follow-ups. Example numbers beginning 0000 have outbound chat and calls disabled.
5. Signed, Not interested and Do not contact clear the next reminder. Do not contact also disables WhatsApp permission and revokes shared links. Managers can reopen following renewed permission.
6. Executives see owned prospects. Admin, Head and Manager see all prospects and maintain the material library. Admin manages logins. Do not expose the local demo or its shared credentials to the internet.

## Build and deployment

Build frontend with npm ci and npm run build, then use build.ps1 with Maven 3.9 and JDK 17+. Stop a running demo before replacing the JAR. Run npm test inside frontend against the local seeded demo with Chrome. AIT_WRITE_TEST=yes runs the upload and follow-up test only on a separate disposable demo at 8879. The demo uses H2. Cloud deployment uses PostgreSQL with Flyway migration V5. The existing Render blueprint specifies paid resources and must not be used for a free deployment as written.

The library stores the actual files in the database, so include them in backup and capacity planning. Production requires a private ClamAV daemon on CLAMD_HOST port 3310 for uploads. Configure CRM_PUBLIC_ORIGIN only for an HTTPS deployment where temporary public links are approved. Links are accessible to anyone with the URL for 72 hours. Deleting the file invalidates its links. No local link is sent to another device. Review contact retention, browser access, file scanning, consent, database restores and permissions before production. No live WhatsApp or telephone contact was performed during testing.

## Dashboard shortcuts

Use the checkmark on a reminder to record completion. Choose a future action and time in IST or uncheck scheduling to leave the enquiry open without a reminder. Completed today shows the history for this date. Earlier completions remain in each prospect's History.

WhatsApp icons link directly to permitted contacts. Select WhatsApp Web or WhatsApp Desktop app on the toolbar. The choice is local to this browser. On a phone the wa.me link hands off to the device. Use the prospect's WhatsApp tab for message text and company material. Nothing is automatically sent.

## Vercel frontend

Import the repository root with the Other preset. Deploy the Java Docker service with PostgreSQL separately first. Set CRM_API_ORIGIN on Vercel to its HTTPS origin without a trailing slash. The build creates same-origin routes for authentication, API requests, health checks and shared documents. Keep the database credentials and admin password on the Java host only. Use isolated services for previews. Verify /ready, /api/session, sign-in and a test upload before entering prospect information.
