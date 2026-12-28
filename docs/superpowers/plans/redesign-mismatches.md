# Differences between the approved mockups and the app

Updated 2026-12-27 after the gap pass. These are kept on purpose: matching the mockup would drop
information the app shows today, or needs something the server does not send (spec rules).

| Screen | Difference | Why |
|---|---|---|
| Home | Queue card shows status next to the client | app shows it |
| Home | Header also shows "Due today" and "New alerts" when not zero; company tiles only for figures above zero | app shows them |
| Root headers | Alerts and notification buttons stay next to each screen's own icon | spec |
| All headers | Offline notice sits above the header's own content | plan |
| Drawer | Profile, dark mode and sign out stay pinned under a divider | app |
| Tickets | No count on the "Open" chip; cards show client and assignee | the list is paged; app shows them |
| Ticket | Bottom buttons are Reply to Client and Add Note | plan |
| Ticket | No clock icon in the header | there is no screen behind it |
| Ticket | Reply cards keep delete and Remote / On-site; worksheet cards keep tick box and delete | app actions |
| Alerts | A status tag stays beside the severity tag | app shows it |
| Notifications | Title is the message with the timestamp under it | the server sends no title |
| Search | Ticket rows show status and client | app data |
| Client | Header shows city and open count; no Email tile on Info | a client record has no email address |
| Appointments | Cards also show technician, notes, address, status and the "#number" link | app shows them |
| New appointment | Keeps the "Set an end time" tick box | an appointment may have no end |
| Time summary, reports | Ticket counts and priority split stay on the rows | app shows them |
| Profit & loss | Monthly income, expense and profit table under the chart | app shows the figures |
| Dark theme | Navy buttons are faint against dark cards | as drawn |
| Sign in | Company logo above the title when the server has one | app |
| Certificate | Trust button and warning stay as before | security wording and check unchanged |
| Ticket, Log Time | Opens the reply sheet with the time filled in, not a separate timer sheet with Billable chips | existing behaviour; billable is set per ticket, a reply cannot carry it |
| Lists and details | Dates read 12/18/2026, not "Dec 18"; notifications show date and time, not "4 min ago" | the format used across the app |
| Scan | Torch button and the hint over the camera, instead of a search button and a hint in the header | app |
| Notifications | "Mark all read" is a button; no tick icon in the title bar | same action once |
| Outtake | Form name, ticket subject and client sit in a card, not in the header | app shows them |
| Fill worksheet | Header names the checklist without the ticket number | the worksheet data the screen loads has no ticket number |
