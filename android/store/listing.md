# Google Play listing: PingTick - Network Monitor

## App name (30 max)
PingTick - Network Monitor

## Short description (80 max)
Watch hosts, ports, SSL certificates and DNS. Get alerted when something drops.

## Full description (4000 max)
PingTick keeps an eye on the devices and services you care about and tells you the moment one stops answering.

Add a router, a NAS, a server, a website or a DNS name, pick how often to check it, and PingTick shows everything in one list: what's online, what's down, and how fast each one replies.

CHECKS
• Ping: reply time, reply address and TTL
• TCP port: is the database, SSH or web port open?
• SSL certificate: days left before it expires
• DNS lookup: does the name still resolve?

ALERTS
• A notification when a target goes down, after the number of failed checks in a row that you choose, so one dropped packet doesn't wake you
• A notification when it comes back
• Certificate warnings at 30, 14, 7 and 1 days left

INSIGHTS
• A latency chart and the full check history for every target
• Min, max and average reply times, and % failed
• Export a target's history as CSV and share it

MADE FOR EVERYDAY USE
• Keep monitoring with the app closed, with a small ongoing notification, and resume after a restart
• Sort by status, name, host, result, % failed or date added
• Tags to group targets, plus light and dark themes
• Keep history for 1, 7, 30 or 90 days

PRIVATE BY DESIGN
No account, no ads, no analytics, no tracking. PingTick only contacts the hosts you add. Your targets and history stay on your phone.

Free and open source (MIT). PingTick is also available as a portable network monitor for Windows: https://mtaalamtech.github.io/pingtick/

## Category
Tools

## Tags
Network tools, Utilities

## Contact
Email: info@mtaalamtech.com
Website: https://mtaalamtech.github.io/pingtick/

## Privacy policy
https://mtaalamtech.github.io/pingtick/privacy-android.html

## Graphics (this folder)
- icon-512.png
- feature-1024x500.png
- phone-1-05-list.png, phone-2-08-insights-ok.png, phone-3-22-dark.png, phone-4-14-settings.png (1200x2400)

## App content answers
- Sign-in details: no restricted parts
- Ads: no
- Government app: no
- Financial features: none
- Health: none
- Advertising ID: not used
- Target audience: 18+ (general-purpose utility, not directed at children)
- Content rating (IARC): category "All other app types"; no violence, sexuality, language, drugs, gambling or user interaction; no sharing of location; no purchases
- Data safety: no data collected, no data shared (checks go only to hosts the user enters; nothing is sent to the developer)
- Foreground service (specialUse): continuous network monitoring of user-added hosts, started by the user's "Keep monitoring when closed" setting; needs a short video showing that toggle and the ongoing notification

## Foreground service declaration (Special use > Other)
PingTick is a network monitor. When the user turns on "Keep monitoring when closed" in Settings, a foreground service keeps checking the hosts the user added (ping, TCP port, SSL certificate expiry, DNS) on the interval the user chose, and posts an alert when one goes down or comes back. The service shows an ongoing notification with the live status (for example "1 offline, 4 online of 5"), and the user can stop it at any time by turning the setting off. The checks must run continuously and on time to detect outages within seconds, which WorkManager's deferred, batched scheduling cannot guarantee, and none of the other foreground service types covers network monitoring.

Video link: https://www.youtube.com/watch?v=6hkdLY9H6A0 (unlisted, Mtaalam Tech channel)

## Closed test release
- Track: Closed testing - Alpha, all 178 countries
- Release name: 1 (1.0.0)
- Notes (en-GB): First release of PingTick for Android: ping, TCP port, SSL certificate and DNS checks, alerts when a target goes down or comes back, latency charts, CSV export and background monitoring.
