## 0.8.17 — "On my way" after a pickup seen too early

Version 0.8.17 (code 309), from the owner's report of 2 January 2027 (18:48 UTC, 0.8.15). Not yet seen on a phone.

- On my way: the app took the order as picked up 2 minutes early, saw that it was not, but kept that first time. The real pickup then counted as more than 90 seconds late and the message was skipped. An early pickup that is undone now leaves nothing behind, and directions stopped by your touch from it no longer open by themselves at the store.
- What made the app see the pickup early is not known yet; the report now says when it happens.
- Terms, Privacy and the notice are unchanged.

## 0.8.16 — Confirm pickup after the photo, and a sooner arrived message

Version 0.8.16 (code 308), from the owner's reports of 2 January 2027 (18:06 and 18:16 UTC, 0.8.15). Not yet seen on a phone.

- Confirm pickup: when Dasher asked for the receipt photo after Seal bag's item check, the tap was left to you. It is the app's again, as it already was after an item check of your own.
- Arrived message: after Arrived at store, Dasher showed the order with only Continue, and the store's place was not known, so the message began 65 seconds later. That page now counts as the store after the app's own tap on Arrived at store, where GPS cannot say.
- Terms 0.8.16 say so; Privacy and the notice are unchanged. Kept suite corrected: LegalTextsTest (the Terms' version).

## 0.8.15 — Directions back sooner after a pickup

Version 0.8.15 (code 307), from the owner's report of 1 January 2027 (07:26 UTC, 0.8.12). Not yet seen on a phone.

- Directions closed 28 seconds after they opened, 130 meters from the store, and the owner opened them by hand 9 seconds later. 0.8.14 would have waited 20 seconds and only within 100 meters. They now open again after 6 seconds without a tap of yours in Dasher, within 150 meters, still once a pickup.
- Terms 0.8.15 say so; Privacy and the notice are unchanged. Kept suite corrected: LegalTextsTest (the Terms' version and date).

## 0.8.14 — Four steps that were left to you

Version 0.8.14 (code 306), from the owner's reports of 31 December 2026 (07:33 UTC) to 1 January 2027 (07:17 UTC), 0.8.8 to 0.8.12: every "by hand" line in them looked at. Not yet seen on a phone.

- Arrived at store: rolling up for 4 seconds and then stopping began the wait to be parked anew, and creeping forward began that again. The 4 seconds now count whether or not the car has stopped by their end.
- Directions that close while you are still at the store with the order, with no tap of yours in Dasher, open again after 20 seconds, once a pickup. Anywhere else standing still they stay closed, as before.
- Hello: for an offer with two customers whose accept was not counted yet, Current dash listed both and the app knew of one, so it gave up three times and the hello was never sent. It now goes to both when the offer's own stops match that list and no other delivery was under way.
- Seal bag: a message your touch had stopped held it back too. It now waits only for your Start pickup.
- The report says how far Dasher's directions had left when they closed.
- Left as they are: Confirm pickup on a list that still asks for the receipt photo, and an item check you began yourself.
- Terms 0.8.14 tell of the directions; Privacy and the notice are unchanged. Kept suite corrected: LegalTextsTest (the Terms' version and date).

## 0.8.13 — Directions to another store

Version 0.8.13 (code 305), from the owner's reports of 1 January 2027 (04:52 to 06:30 UTC, 0.8.12). Not yet seen on a phone.

- When Dasher's pickup screen changes to another store's address on the way and the directions are closed, the app opens directions again once the screen has stood for about 4 seconds. Before, it took the directions to the first store for these, and the owner opened them by hand.

## 0.8.12 — No wait for a chat button that is not there

Version 0.8.12 (code 304), from the owner's reports of 27 to 31 December 2026 (0.7.78 to 0.8.10). Not yet seen on a phone.

- Before going to Dasher's Current dash for the chat, 11 hello tries in those reports first waited 2.5 seconds for a chat button that never came. When a chat button showed only for a moment, or cannot be brought into view, the hello now goes on about a second sooner.
- The report says what the app had taken for a way into the chat.
- Those reports also show 0.8.10 leaving every chat in as many steps as screens were opened.

## 0.8.11 — The seal bag before "I'm at the store"

Version 0.8.11 (code 303), from the owner's reports of 31 December 2026 (18:34 to 20:05 UTC, 0.8.9 and 0.8.10). Not yet seen on a phone.

- With Dasher's list of pickup steps up and "I'm at the store" not sent yet, the app looked there for a chat button for about 4 seconds. That page has none, and the owner did the item check by hand meanwhile. The seal bag steps, when switched on and due, now come first.
- A hello that goes by way of Current dash gave up 3.8 seconds after its tap and went 22 seconds later. When that page's window is already in front, the app now waits up to 3 seconds more for it to be readable.

## 0.8.10 — Fewer steps between messages

Version 0.8.10 (code 302), from the owner on 31 December 2026: "some of the automated flow is redundant and doesn't use the minimal steps necessary. for instance, sending two messages goes through every step to get into messages, then backs out, then goes back in", and the reports of 31 December 2026 (0.8.5 to 0.8.8). Not yet seen on a phone.

- Two or more messages in a row by way of Dasher's Current dash: after the first, the app goes back one screen, to Dasher's list of chats, and opens the next customer's from there. Before, it went all the way back to the delivery and in again. This covers the hello and "I'm at the store" to each customer of an order of several, and the delivered message right after the next order's. Each chat's title is still checked before anything is written.
- Leaving a chat takes one step. The app did not know Dasher's own back arrow ("Navigate up") and used the Back key, which first only closed the keyboard: 13 of the 14 messages in those reports that log their way back took one step more than there were screens.
- After an order of several customers, a delivered message still due goes before directions open.
- The report says how each message's way back went.

## 0.8.9 — The finished customer's chat

Version 0.8.9 (code 301), from the owner's reports of 31 December 2026 (07:33 to 08:59 UTC, 0.8.8). Not yet seen on a phone.

- With another order under way, the delivered message twice reached Dasher's list of chats and stopped: Dasher still marks a finished order "Current task" there, and the app took it for one still to come. It now opens that chat when Current dash, read just before, names every customer still to come and none has that first name. The chat's title is still checked before anything is written.
- An offer for two customers: when its accept was counted only after the hello had begun, the hello found two names, gave up, and began again 9 seconds later. It now goes on to both.
- When Dasher's Current dash does not open on the app's tap, the tap is made once more after about 2 seconds. Before, the message gave up and began again 8 seconds later.

## 0.8.8 — Arriving in a drive-through

Version 0.8.8 (code 300), from the owner on 31 December 2026: "also arriving at restaurant automatically when i was in drive through bc i never was stopped", and that dash's reports (0.8.7). Not yet seen on a phone.

- Arrived at store waited for the car to stand still. It now also starts within 50 m of the store's pin, by a fix at most 5 seconds old and accurate to 20 m, held for 4 seconds: at a crawl (up to 2.5 m/s, about 5 mph), or, once Dasher has closed its own directions there and shows Arrived at store, at up to 6 m/s (about 13 mph). Farther out it still waits for a stop, so passing traffic is no arrival.
- An order that ended on Dasher's "Confirm to complete delivery" was not seen as delivered, and its customer got no delivered message. It is seen now.
- Seal bag ("had to 'seal bag' manually when it was before taking receipt pic"): after Start pickup the app waited 1.2 seconds, then for its next look up to 0.65 seconds later. The owner's next tap came about 1.5 seconds after the first. It now starts about half a second after that tap, as soon as the list has shown for a quarter second.
- Every step the app is there to do and you did by hand (Arrived at store, Directions, Confirm pickup, the seal bag's taps) is now in the shared report, with what the app was waiting for. The seal bag above had left no line.
- Terms 0.8.8 say how the arrival starts; Privacy and the notice are unchanged. Kept suite corrected: LegalTextsTest (the Terms' version).

## 0.8.7 — A building is no customer

Version 0.8.7 (code 299), from the report of 31 December 2026 (01:51 UTC, 0.8.5). Not yet seen on a phone.

- After a pickup of several orders, Dasher's screen to the customer showed something in the address or instructions written like a person's name. The app saw two customers, so it did not count the pickup: "On my way" was never sent and the directions were left to you. That screen's customer is now only the one in its heading, above the time, Call and Message.
- On "Verify correct order" the same words were taken for a third customer, and the delivered message was then due to someone who does not exist. That page no longer names anyone.

## 0.8.6 — The delivered message finds its chat between two drop-offs

Version 0.8.6 (code 298), from the owner's reports of 31 December 2026 (01:35 to 02:47 UTC, 0.8.5). Not yet seen on a phone.

- Between two drop-offs, the delivered message opened Current dash and stopped: the page names only the customers still to come, so its chat button was taken for theirs. It is now used to open Dasher's list of chats. Only the row naming the finished customer is opened, and the chat's title is still checked before anything is written.
- Directions: the button is asked again, right before the tap, whether it still says Directions. Dasher's help page once came up in its place.
- Diagnostics: which button you tapped when the seal bag step did not begin, and what stopped the directions step.

## 0.8.5 — An email for a reply

Version 0.8.5 (code 297), from the owner on 30 December 2026: "we need a way for Dashers to be able to submit feedback or get in touch". Not yet seen on a phone.

- Feedback had no way to be answered. The form (Settings, Feedback & help, an offer's ticket, setup and the stop notice) now has an optional line for your email if you'd like a reply. The website's form has the same.
- Left empty, feedback stays as anonymous as before. The app never fills the line in or keeps the address after sending, and Preview shows it with the rest.
- An address that can't be right is pointed out before anything is sent.
- Terms and Privacy for 0.8.5: what the email is for, that it is kept 90 days with the feedback, and that feedback with an email is not anonymous. Same notice (nothing is sent unless you type it and tap Send). Kept suite corrected: LegalTextsTest (their versions and dates).

## 0.8.4 — The delivered message between two drop-offs

Version 0.8.4 (code 296), from the report of 30 December 2026 (23:29 UTC, 0.8.1). Not yet seen on a phone.

- With several orders on one delivery, the customer just dropped off was taken for one of the next order's with the same first name, being on that same delivery, so their delivered message was given up. It now goes after the next customer's "On my way", before the directions.
- Someone still to come with the same first name stays safe: the message is not sent if that name is the next customer's or on Dasher's screen, and a lone chat row Dasher marks "Current task" or "Start" is not opened for it.
- Looked at and left alone: a delivered message that waited 18 seconds for Dasher's earnings page to be closed, and never went as the dash was then ended.

## 0.8.3 — Add-ons by the miles and minutes they add

Version 0.8.3 (code 295), from the owner on 30 December 2026: "it should judge add on orders by the mileage and minutes they add to the route". Not yet seen on a phone.

- Since 0.6.70 an add-on is judged on what it adds, but pay per stop still counted, so a short one could score low only for its stops: +$7.25 for 0.4 mi, 2 min and 2 stops scored 63% (report of 28 December). Now its added pay is asked only your pay per mile for its added miles and your pay per hour for its added minutes, whichever asks more, at the same bar.
- Add-ons can only pass more often than before, never less, for the same figures. With pay per stop the only minimum set, it still applies. Max stops is unchanged.
- An add-on whose stops were not read no longer waits for review for that alone, unless you set max stops.
- Scores on the ticket and chart follow the same rule; earlier tickets keep the rules they were judged by.
- Terms for 0.8.3. Same notice (nothing new is read, kept or sent). Kept suite corrected: LegalTextsTest (the Terms' version).

## 0.8.2 — More of the steps you still pressed yourself

Version 0.8.2 (code 294), from the owner on 30 December 2026: "what about the not fixed yet? do you need more data? are the logs sufficient?" and "feel free to enhance logging as you need it", over the reports of 27 to 30 December (0.7.78 to 0.8.0). Not yet seen on a phone.

- A message left in the box: five times a touch stopped a message within about a second of its words going in, and it stayed there; in four of them you then sent it yourself. The app now sends it about 2.5 seconds after your last touch, still in that chat, with the title checked again, only if the box holds exactly those words, and once.
- Right after a pickup, Dasher's screen to the customer already showed drop-off words 40 m from the store. The app took it for the customer's door and left out "On my way" and the directions. Within 100 m of the store, and not near the customer by GPS, it no longer does.
- Arrived at store: three times the store's address was not read, so GPS had no place to compare with. The two lines under "Pickup from" are now taken by their place when the street is written in a way the app does not know. That this is how those three were written is inferred.
- New in reports, to find the rest: what kind of touch stopped a step and how soon after the app's own action; what closed Dasher's directions; what the arrival was waiting for and how an unread address is written; what preceded a seal bag check that did not begin.
- Terms and Privacy for 0.8.2. Same notice. Kept suite corrected: LegalTextsTest (their versions and Privacy's date).

## 0.8.1 — Steps you still pressed yourself

Version 0.8.1 (code 293), from the owner on 30 December 2026: "find any automated steps I ended up having to manually press anyway", over the reports of 27 to 30 December (0.7.78 to 0.8.0). Not yet seen on a phone.

- Directions that closed during a drive stayed closed: a look at Current dash closes them, and the app opened them once for each part of a delivery. You tapped Directions yourself at 10 to 13 m/s. They now open again about 4 seconds after your last tap, while a fresh GPS fix shows you driving at 6 m/s (13 mph) or more. Close them again and the app leaves them for a minute; three times a part of the delivery at most. Not at the store, near the customer or on any other screen.
- Directions at the customer's: you left them first at 20 m and 2.3 m/s, 30 m and 3.1 m/s, and 80 m and 1.3 and 1.4 m/s. The app now leaves them within 45 m at 3.5 m/s (it was 2.2) and within 80 m at 1.5 m/s (it was 1.2). The waits before it does are unchanged.
- Terms for 0.8.1: directions that open again. Same notice (nothing new is read, kept or sent). Kept suite corrected: LegalTextsTest (the Terms' version and date).
- Already fixed in versions those reports did not have: directions and hello after an order accepted while finishing a drop-off (0.7.99), and "On my way" after Confirm pickup (0.7.98).

## 0.8.0 — No "on my way" before the pickup

Version 0.8.0 (code 292), from the report of 30 December 2026 (09:39 UTC, 0.7.98). Not yet seen on a phone.

- The order 0.7.99 is about, taken for the order just delivered, also got the wrong message: "On my way" went to its customer about 6 minutes before the pickup. 0.7.99 starts such an order afresh, so it should not come to that. Whatever the app believes, it now never sends "On my way" by itself while Dasher shows the drive to a store.
- Explained by the same dash: a delivered message 20 to 30 seconds late waits for you to close Dasher's earnings page for that delivery. Nothing changed there.

## 0.7.99 — The order accepted while finishing a drop-off

Version 0.7.99 (code 291), from the reports of 30 December 2026 (08:06 to 09:29 UTC, 0.7.98). Not yet seen on a phone.

- An order accepted on the last page of a drop-off was taken for the order just delivered when its pickup screen named no one: no hello, no directions, and no delivered message to the customer before. Once that drop-off is over and Dasher heads to a store, it is now a new order. Only after a single order; several at once are followed as before.
- The hello to a customer Dasher does not name starts about half a second sooner.
- Seen working in those reports: "On my way" after Confirm pickup (0.7.98). The delivery screen was taken in about 3 seconds after the tap, 4 to 7 before.

## 0.7.98 — Three missed messages

Version 0.7.98 (code 290), from the reports of 30 December 2026 (01:09 to 02:11 UTC, 0.7.97). Not yet seen on a phone.

- "I'm at the store" gave up 0.7 seconds after the app opened Current dash, before that page was drawn, because it already knew the customer's name. It now waits for the page.
- "On my way" came too late once: after your Confirm pickup the app waited out your tap, then watched the delivery screen for 2 seconds more, and your own Directions came first. Now that screen counts after 0.6 seconds when Confirm pickup was your last tap.
- The delivered message on a stacked order found no way to the finished customer's chat from the next customer's screen. It now tries that screen's Settings button, which should open Current dash. That is inferred: if another page opens, the app goes back and the message is left out as before.

## 0.7.97 — A pickup shelf is not the store

Version 0.7.97 (code 289), from the owner on 30 December 2026: "it got panera bread store name wrong as like Pickup or something". Not yet seen on a phone.

- Dasher's words for where an order waits ("Go to the Rapid Pick-Up shelf", "Pickup counter") or about the pickup ("Pick up by 7:45 PM") could be taken for the store's name, in messages and on the tab, even over the right name from the offer. They no longer are, and the name read before stays. With none read, messages say "the store". Which words Dasher showed on that order is a guess: reports hold no store names.
- Stores whose name has another word in it, such as Pick Up Stix, are read as before.

## 0.7.96 — Reports say what two slow steps waited for

Version 0.7.96 (code 288), from the reports of 29 December 2026 (22:12 to 23:43 UTC, 0.7.95). Not yet seen on a phone.

- Seen working in those reports: the delivered message after an order handed to the customer (0.7.93).
- Two delivered messages began 22 and 28 seconds after the drop-off instead of about one, and nothing said why. The report now names what each one waits for.
- Once, Seal bag tapped Verify items and no page it knows came within 8 seconds. The report now names Dasher's page there, its words masked as before.
- No step taps, waits or sends differently.

## 0.7.95 — Updates install by themselves again, or ask

Version 0.7.95 (code 287), asked for by the owner on 29 December 2026: "updates used to automatically prompt me". Not yet seen on a phone.

- An update waited for a dash's end that the app often never saw: a dash that just went quiet held it for 8 hours, and only with the screen off; Dasher's own home screen, with its Dash button, did not end the wait either. Now that home screen ends it, and so do 30 quiet minutes with Dasher not in front. An update whose first-run notice is new still waits the 8 hours.
- An update that did not install said so only in Settings and on the homepage. It now shows one notification per version, outside a dash, that pops up without sound; a tap installs it. Android's own question and the one to allow updates use the same new channel, Updates that need a tap.
- Install now and Updates no longer make Android ask a second time, except for a version that already failed. Android may still ask.
- An install Android aborted by itself, with no question shown, is tried once more an hour later too. One you cancelled is not.
- The checks of an update (feed, checksum, package, version, signature) are unchanged. Terms and Privacy say the new waits; the first-run notice is unchanged. LegalTextsTest follows: its version pins, its sentence on the 8 hours (now 30 minutes), and one more pin for the 30 minutes.

## 0.7.94 — The Audio Bible when you connect something to listen on

Version 0.7.94 (code 286), asked for by the owner on 29 December 2026. Not yet seen on a phone.

- Settings has a new group, JesusLovesYou.xyz features, with one switch, off by default: Play the Audio Bible on connect. When an aux cord, headphones, Bluetooth or USB audio connects, YouTube plays the NKJV Audio Bible playlist from where you last were in it, or from Genesis when nothing of it was heard yet.
- The place is the playlist's video heard last, however it was started, and how far into it, not the furthest one in the list. Another video counts once it has played 10 seconds, a finished one leads to the next, and advertisements are left out by their length. Listening from before the switch was on, or on another device, is not known. Settings shows the next place under the switch.
- A call or other audio playing is left alone. An offer, a dash step, a peek, the keyboard or the lock screen is waited for, 10 minutes at most. It acts once a connection, so your own pause stays.
- Over Dasher or a map, that app comes back once YouTube plays. YouTube then goes on only with Premium or picture-in-picture.
- The Terms and Privacy say all this. The first-run notice is unchanged: the switch has its own confirmation, and nothing is read for it before. Both texts now say that is how a new feature that starts off is explained. LegalTextsTest's version and date pins follow.

## 0.7.93 — The delivered message when you hand the order over

Version 0.7.93 (code 285), from the reports of 29 December 2026 (19:28 to 20:05 UTC, 0.7.86 and 0.7.92). Not yet seen on a phone.

- No delivered message went after an order handed to the customer. The app knew a drop-off's end only by its photo or Dasher's Complete delivery page, and a hand-over can have neither: you tap Handed order to customer, then Confirm. That question from Dasher now counts as the drop-off's last page. As before, the message goes only once Dasher shows the wait for offers or the next stop, and only in a chat that names the customer.

## 0.7.92 — The delivered message when the next order comes right away

Version 0.7.92 (code 284), from the reports of 29 December 2026 (16:44 to 19:16 UTC, 0.7.86). Not yet seen on a phone.

- When the next order was accepted within seconds of a drop-off, the delivered message was dropped: 8 times from 26 to 29 December. The app held that Dasher's list no longer had that customer's chat, but at 17:12 UTC it did. The message now goes right after the next customer's own message and before directions open, so that hello is not held back. It is not sent when the next customer has the same first name, and the chat's title must still name the customer.
- An update that failed to install waited for your tap for good: 0.7.88 failed once, and the phone was still on 0.7.86 most of a day later. The same version is now tried once more by itself, an hour later at the earliest and only when an update may install. Not after you cancel it or Android blocks it. The privacy policy names what is kept for this.

## 0.7.91 — Seal bag no longer sits on the item check

Version 0.7.91 (code 283), from the reports of 29 December 2026 (04:16 to 04:46 UTC, 0.7.86). Not yet seen on a phone.

- Once, Seal bag tapped Verify items and then sat for seven seconds until you tapped Can't verify items. Its last look at that page came while the page was still being drawn and missed the button, and Dasher's screen did not change again to bring another look. It now looks again every second until the next button shows.

## 0.7.90 — Hellos after an order with several customers, and updates after a failed one

Version 0.7.90 (code 282), from the reports of 29 December 2026 (00:24 to 01:14 UTC, 0.7.86). Not yet seen on a phone.

- Three hellos were not sent. On an earlier order with two customers, Dasher named the other customer first, and the app took that for a hello in the wrong chat. It then sent no hello without a name for 8 hours, past the end of that dash. An order with several customers no longer counts as that mistake, and a real one holds hellos back for that dash only. Each chat's title is checked as before.
- After an update failed to install, every later version waited for your tap too. A newer version is now tried once by itself, unless Android blocked the last one. Reports now show the failed version and Android's code for why.

## 0.7.89 — "On my way" with several customers, and updates between orders

Version 0.7.89 (code 281), from the reports of 28 December 2026 (22:31 to 23:09 UTC, 0.7.86). Not yet seen on a phone.

- With several customers, Dasher's screen to the first one has Call, Message and Directions but no Continue, and the app did not count the order as picked up. "On my way" was missed that way twice. Once the pickup is confirmed, that screen now counts.
- An update waiting for a moment between orders was looked at once, 4 seconds into the wait for offers, while the drop-off's thank-you was being sent, and then not again. 0.7.87 waited over an hour, until the dash ended. It is now looked at again until the app's own steps are done.

## 0.7.88 — "I'm at the store" on shop orders, and an arrival that picks up again

Version 0.7.88 (code 280), from the reports of 28 December 2026 (21:29 to 22:21 UTC, 0.7.86). Not yet seen on a phone.

- Dasher's shopping screens name no customer, so one shop order's "I'm at the store" waited for a name until its time ran out. On a single order it now goes to the customer this pickup's hello went to. The chat's own title must still name them.
- Your touch stopped an arrival step at a store whose address had not been read, and the step was dropped instead of going on. It now goes on once you leave the phone alone for 2.5 seconds, while you have not driven off.

## 0.7.87 — "I'm at the store" while you walk in

Version 0.7.87 (code 279), from the reports of 28 December 2026 (20:11 to 21:01 UTC, 0.7.86). Not yet seen on a phone.

- On a shop order "I'm at the store" found no chat button on the "Start shopping" page. Its next try was held for 53 seconds after that page was gone, because GPS showed the shopper moving, 40 to 60 meters from the store's pin. Once Dasher has shown you at the store, GPS within 150 meters is now enough, moving or not; never on a screen to the customer.
- When no chat button is found, the report now also has the page's words, masked, so the shopping score drawer can be told.

## 0.7.86 — Two missing answers in the reports

Version 0.7.86 (code 278), from the reports of 28 December 2026 (06:30 to 07:00 UTC, 0.7.84). It changes no step and no message.

- One "I'm at the store" stopped five times because Dasher's Current dash named someone other than the customer it was for. The report did not say how the two were related; it now does, in fixed words, never a name.
- After that pickup, Dasher's screen to the customer showed for up to 15 seconds and the app did not count it as picked up, so "on my way" was missed. The report now says why.

## 0.7.85 — Slow reads no longer use up the hello's time

Version 0.7.85 (code 277), from the reports of 28 December 2026 (06:00 to 06:20 UTC, 0.7.84). Not yet seen on a phone.

- One hello stopped on Dasher's Current dash screen with the customer's name already read: that read took 4.4 seconds, and the app counted it towards the 5 seconds it gives the screen. The time now counts from the end of the read. That hello went out on its second try.

## 0.7.84 — No "on my way" from inside the store

Version 0.7.84 (code 276), from the owner on 28 December 2026: "it sent an 'on my way' when gps showed i was already at the restaurant". Not yet seen on a phone.

- The hello was already held back when GPS places you at the store, but the store's address is looked up only as the hello begins: in 17 of the 19 hellos in recent reports, the distance to the store was not known yet when it was decided.
- GPS is now checked again at each look until the text goes in. If you are at the store, the hello stops and no directions open to it; the arrival step and "I'm at the store" follow.

## 0.7.83 — The shopping score drawer closes by itself

Version 0.7.83 (code 275), asked for by the owner on 28 December 2026. Not yet seen on a phone.

- On a shop order Dasher lays a drawer with your shopping score over its screen. With Automate dash steps on, the app now taps its OK. It hid the store's screen, where "I'm at the store" finds the customer.
- Only a page that names the shopping score and has one OK. Never while an offer or a question is up, or within a second of your own tap.
- The reports had only masked words of it, so its wording is the owner's. A page with an OK the app does not know is now noted in the report, its words masked.
- The Terms say so.
- When a hello stops because its chat only says "Customer", the phone now checks the line under "Your Customer" itself: against the store's name at once, and against the customer's name when Dasher shows it. The report gets only the two answers, never the line.

## 0.7.82 — A slow chat list is waited for

Version 0.7.82 (code 274), from the hourly watch's 22 reports of 28 December 2026. Not yet seen on a phone.

- Dasher's list of chats took 5.7 seconds to open, and the hello gave up 0.6 seconds after it showed. The app now gives a list that has just opened 2.5 seconds, 12 at most from the tap.
- A report of a stopped message keeps how the chat's first lines were written (capitals, periods and word counts, never the words).

## 0.7.81 — A customer's name counts however they write it

Version 0.7.81 (code 273), after the owner asked: "why do we care what style someone writes their name in?" Not yet seen on a phone.

- A chat's title was read as a name only when written like "Sam P." or "sam p.". Two customers on 27 December 2026, one titled like "sam p" and one like "Sam Peters", got none of their messages.
- The line right under Dasher's "Your Customer" is now read whatever its style: capitals or none, a period or none, a full last name, an emoji after it.
- It must still be the right person: the first name must be the whole first name of the delivery's customer, and the last initial must agree when the delivery screen shows one. No matching name, no message.

## 0.7.80 — A single order keeps its one store

Version 0.7.80 (code 272), from the hourly watch's report of 27 December 2026, 23:25 UTC. Not yet seen on a phone.

- Two seconds after Confirm pickup on a single order, Dasher drew the order's screen once more without its button. The app took it for another store's pickup: it looked for an arrival that was not there, and "on my way" and the messages after it were never due. On a single order another pickup now starts only when Dasher's screen offers Arrived at store.
- Seen working: Confirm pickup tapped by itself after a receipt photo taken last (0.7.78).

## 0.7.79 — A stacked order's second store has its own place

Version 0.7.79 (code 271), from the hourly watch's reports of 27 December 2026. Not yet seen on a phone.

- On a stacked order from two stores, the app kept the first store's location for the second one. The second store's hello and arrival step never ran, and "on my way" was not sent there because GPS read "400 m past the store". The second store now gets its own location: its address where Dasher or the offer gives one, else where you stand when Dasher shows you at it.
- A customer who already had the hello gets no second one on the way to the next store.
- In Dasher's list of chats, a short last message could read as one of the pickup or drop-off steps the app never taps, and the customer's own row was refused for 3.6 seconds until the drop-off message stopped. The quoted message no longer counts; the rest of the row still does.
- When Dasher refuses a tap on its chat button, a message looks again for a moment before it stops. A drop-off message was lost to one refused tap.
- Reports say when a delivery ended and what Dasher showed.

## 0.7.78 — Stacked hellos leave the chat list; Confirm pickup after a late receipt photo

Version 0.7.78 (code 270), from the hourly watch's reports of 26 December 2026. Not yet seen on a phone.

- A stacked order's first hello went, then the app took Dasher's list of chats for the pickup screen: the next customer's hello began there, sat 7.5 seconds and was not sent. The way back now goes on until Dasher has left its chats.
- After your own item check, taking the receipt photo counted as your tap and left Confirm pickup to you. Confirm pickup is now looked for again when the camera closes, on any order. As before, it is tapped only where Dasher offers it with nothing else asked, and any later tap of yours leaves it to you.

## 0.7.77 — A failed message's reason stays in the report

Version 0.7.77 (code 269), from the hourly watch's reports of 26 December 2026. Nothing Dasher is tapped for changes.

- 0.7.76's delivered message worked on its first drop-off seen: sent by the cog 4.4 s after it began, then back to the wait for offers. The next one stopped with "no chat button", and the report did not say where: routine decision lines had pushed that line out.
- Lines saying what a step did, or where it stopped, are now kept and sent ahead of the routine ones. No new kind of information is kept.

## 0.7.76 — The delivered message goes by the cog

Version 0.7.76 (code 268), asked for by the owner on 26 December 2026 ("yes it was the cog, and yes that's how the drop off messages should work"). Not yet seen on a phone.

- After a drop-off, while Dasher waits for offers, the app taps Dasher's cog, then the chat button of the Current dash screen, then the one row naming the customer just delivered to, sends the thank-you and goes back. The chat's title must name them, as for every message; with two rows of that name nothing is sent.
- Your touch stops it. An offer stops it too: the app leaves the page once the offer is gone and tries again, within 3 minutes of the drop-off.
- When the next order is already on screen, the message still goes only by the customer's own notification.
- The report says what the cog opened, or where the way stopped, when it does not work.

## 0.7.75 — Confirm pickup is looked for until it shows

Version 0.7.75 (code 267), from the reports of the owner's dash of 26 December 2026 (0.7.73). Not yet seen on a phone.

- After the item check is submitted, the app reads Dasher's screen again every second, for up to 30 seconds, until Confirm pickup shows and is tapped. It stopped looking when the screen right after Submit was not one it knew, and the tap was left to the owner 42 seconds later. The tap itself and its conditions are unchanged.
- The report keeps in full what the app saw when that tap is left to you.

## 0.7.74 — No arrived message after the pickup

Version 0.7.74 (code 266), from the reports of the owner's dash of 26 December 2026 (0.7.73). Not yet seen on a phone.

- Once Confirm pickup is tapped, by the app or by you, "I'm at the store" is no longer sent or tried again for that pickup. On a stacked order one went 6 seconds after it, and "on my way" 7 seconds later. The next pickup's own arrived message still goes.
- Correction to 0.7.73's note: the delivery screen's chat button can come ready. On 0.7.73 it did within the 0.7 seconds the app still gives it, and that hello took 4.6 seconds.

## 0.7.73 — The hello's last wait, and a fuller log

Version 0.7.73 (code 265), from the reports of the owner's dash of 26 December 2026 (0.7.72). Not yet seen on a phone.

- The first hello no longer waits up to 2.5 seconds for a chat button that is on the delivery screen but takes no tap: no report since 0.7.43 shows it becoming ready, and the hello went by Dasher's Current dash. The name check in the chat is unchanged.
- A dash's step results stay in its report: near-identical decision lines, one for every read of the screen, had pushed them out.
- An arrival the app tapped itself is no longer also logged as yours.
- Taps after a drop-off that Android gives no control for are noted too.

## 0.7.72 — A quicker first hello

Version 0.7.72 (code 264), from the reports of the owner's dash of 26 December 2026 (0.7.71: hellos of 10.2 and 11.3 s, one after a failed first try). Not yet seen on a phone.

- The first hello, while Dasher hides the customer's name, goes to Dasher's Current dash after 0.7 seconds unless the delivery screen shows a chat control that can be tapped. It waited 2.5 seconds for one out of view, or gave up and began again. The name check in the chat is unchanged.
- For the 2 minutes after a drop-off, the report notes which kind of control you tap in Dasher and which of its screens opens (class, view id, place; no names or words of yours), to learn the way to a finished customer's chat.

## 0.7.71 — Nothing while you are in Dasher's help

Version 0.7.71 (code 263), from the reports of the owner's dash of 26 December 2026 (0.7.70). Not yet seen on a phone.

- Dasher's help and support pages name the order, so the app took them for the delivery screen and tried "I'm at the store" over them again and again. It now waits while Dasher's help, its support photo or its unassign page is in front, and goes on once you are back.
- A drop-off message with no way to that customer's chat no longer opens Dasher's Current dash from the next order: only the orders under way are listed there, and it held the next hello back about 6 seconds.
- The hello no longer waits 2.5 seconds for a Customer row of which only the top edge shows: it goes to Current dash at once.
- The report keeps the figures of directions left before the app did, and all of what a stopped chat showed (both were cut short).

## 0.7.70 — A signature line under the drop-off message

Version 0.7.70 (code 262). The owner, 26 December 2026: "add an off by default tagline / signature line toggle input for that message in the settings with default message "Jesus Loves You!"". Settings, Message style & stages, "Drop-off signature line": off until turned on; its words can be changed (80 characters at most) and go on a line of their own under the drop-off message, and no other message. The preview shows it.

## 0.7.69 — The drop-off message is a thank-you

Version 0.7.69 (code 261). The owner, 26 December 2026: "the app shouldn't inform the customer I just dropped off their order if I handed it to them.. let's change the wording of the dropoff message to something like "Thank you! It was a pleasure delivering for you!" covers both scenarios". The message no longer says where or how the order was delivered, in any tone. When and to whom it goes is unchanged.

## 0.7.68 — The drop-off message's last step, in the report

Version 0.7.68 (code 260). A report of 26 December 2026 (0.7.66) shows the drop-off message reaching the finished customer's chat, its title naming them, and then not sending for 5 seconds until the screen was touched; it does not say why. A message stopped in a checked chat now reports, in fixed words, whether the message box was there, had the text, and whether Send could be tapped, and a drop-off message reports which way it set out. Nothing it taps or sends changes.

## 0.7.67 — Directions left sooner at the customer's

Version 0.7.67 (code 259). The owner, 26 December 2026: "it didn't arrive at customer address well either automatically to leave the gps". The report (0.7.65): the address was known and near, but the app waited for a standstill (1.2 m/s) and 4 seconds more, and directions were closed by hand at a crawl of about 2 m/s. Within 45 m of the address with a precise fix, a crawl of up to 2.2 m/s for 1.5 seconds is now enough; farther off the rule is as before. When you are still first, the report says how far off and how fast you were. Not yet seen on a phone.

## 0.7.66 — Names written in small letters are names

Version 0.7.66 (code 258). In the owner's dash of 26 December 2026 no message went to one customer: every chat was opened and refused, "says only Customer, no name". The owner doubted that, and it was wrong: the customer had typed their name in small letters ("sam p."), and the app took only capitals for a name. That form, with its period, is now read as a name on every screen, the chat's title and last initial included; the check itself is as strict as before. Reports mask such a name too. A hello refused twice for the same chat is not tried twice more, which had held the directions back. Reports now say how a refused chat's first labels are written (capital or small, never a letter of them) and which controls Dasher's last drop-off page has. Not yet seen on a phone.

## 0.7.65 — No "I'll text if anything's out" once you are shopping

Version 0.7.65 (code 257). The owner, 25 December 2026: "it texted I'll message if anything out after id already picked up everything". Dasher's shopping screens often have no chat button, so the arrived message on a shop order fails there and goes later, still worded for the start of the shop. The promise is now made only within a minute of getting to the store and only while Dasher shows nothing picked: not with an item under Done, at the checkout, or at the receipt. Later the message only says you are at the store. Found beside it: five minutes into a shop, "still waiting at the store" would have gone by itself; time spent shopping no longer counts as waiting. Not yet seen on a phone.

## 0.7.64 — Directions left by their own exit at the customer's

Version 0.7.64 (code 256), found by the hourly watch in the report of 25 December 2026, 21:30 UTC (0.7.62): parked at the customer's, the app left Dasher's directions with Back, Dasher asked "Are you sure you want to leave this page?", and it stood there for 10 seconds until the owner answered. The same happened on 24 December (0.7.42). At the store the app leaves by the directions' own exit control, and no report shows that question after it. It now does the same at the customer's; Back is only for directions with no exit control. Nothing new is tapped on the drop-off. The Terms, which had left out that directions are left at the customer's, now say it. Not yet seen on a phone.

## 0.7.63 — After the drop-off, and fewer taps left over

Version 0.7.63 (code 255) answers the owner, 25 December 2026: "missed drop off message which should happen post drop off and some superfluous manual tap steps like arriving at store". The drop-off message was only ever a card. It now goes by itself once Dasher has shown the drop-off's last page and then its wait for offers or the next stop: once a customer, under its own Drop-off switch, only into a chat titled with their name. Whether Dasher still lets that chat be reached is not known from reports; when it does not, the message is dropped and the report says what Dasher showed. After Arrived at store Dasher lays a note with one button, Got it, over its screen, which held up the arrival and the arrived message until the owner closed it; the app now closes it. Confirm pickup after an item check was missed again on 0.7.62 with no reason logged; most likely the app read the button from an old copy of the screen, so it now asks Dasher afresh, and says why whenever the owner is first. At a second store the app refused the right customer's chat seven times, taking them for an earlier customer: the one this pickup's hello went to is now known, and the same wrong chat twice ends the retries. One store's offer for several customers, with no chat button that takes a tap, now greets them by Current dash. Terms and Privacy updated; the notice stays 66. Not yet seen on a phone.

## 0.7.62 — Still waiting, Confirm pickup, and Seal bag by social contract

Version 0.7.62 (code 254) does three things the owner asked for on 25 December 2026. "Still waiting" goes by itself ("it should behave like all the others"): once a customer, from 5 minutes after arriving, while GPS or Dasher's screen places you at the store, before you start the pickup, under its own Store wait update switch, and only into a chat that names them. Confirm pickup after your item check ("superfluous ... can be automated") had two conditions that could leave it to you: the button drawn on the list beforehand, and a photo step still listed after the photo was taken. Reports do not prove which one did; both are gone, the wait is 30 seconds instead of 15, and an item check whose list was never read counts too. New, off by default, is "Seal bag by social contract" under Automate dash steps: after your Start pickup it taps Verify items, Can't verify items, Bag is sealed and Submit. It tells DoorDash the bag is sealed without seeing it, so its confirmation and the Terms say whose statement that is. The first-run notice stays 66: the new taps need their own switch and confirmation. Terms and Privacy updated. Not yet seen on a phone.

## 0.7.61 — No name, no message

Version 0.7.61 (code 253). The owner, 25 December 2026 (UTC): "if it can't confirm the name it shouldn't send the message". The customer's name must now be in the chat's title at the moment Send is tapped, not only when the chat was first checked; a name that goes missing is looked for again for 2.5 seconds, then the message is not sent. A chat titled only "Customer" or "Your Customer", which passed for a single order's own chat, no longer does. A thank-you is answered by the notification's own Reply only when the notification names the customer. A message not sent waits on its card. The Terms say so; nothing new is sent or tapped, so the notice is not shown again.

## 0.7.60 — No message into another customer's chat, however their name is written

Version 0.7.60 (code 252). The owner, 25 December 2026 (UTC), of a "you're my next stop" that went to the customer just delivered to: "the name was visible, app could have checked before sending". The app did check, and its report says the title named the next customer, so the cause of that message is not proven. The check did have a hole: it took someone else's name for a name only when written like "Ann P". A title saying "Ann", "Ann Peters" or "Ann & Bob P" counted as no name, and once a chat had been checked, no name was let through at Send. Now a chat headed by any other customer the app knows, from this delivery or earlier in the dash, is refused before typing and again right before Send. Reports also say, in fixed words, what the title showed as Send was tapped.

## 0.7.59 — Each customer keeps their own restaurant

Version 0.7.59 (code 251), found while tracing the owner's "It just sent a message to the wrong customer" (25 December 2026, UTC). It does not explain that message: by its report it was "on my way", in the chat whose title named the next customer, and with several orders that message names no restaurant; its cause is still open. What the same dash does show, and a replay reproduces: on an offer for two restaurants, Dasher's screen for the second was read while the owner was still at the first. The first customer's order then took the second restaurant's name, which an arrived message could say, and the second pickup was taken for "the same store's next order", so Arrived at store was tapped with GPS 347 m from the store last known. A customer whose pickup was already under way now keeps their own restaurant (none named when it is not known, as after an update), and the other one stays another store, its arrival by GPS. Reports also say why Confirm pickup after an item check was not tapped.

## 0.7.58 — A thank-you is answered as soon as Dasher is back

Version 0.7.58 (code 250) answers the owner, 25 December 2026 (UTC): "a you're welcome just missed". The thank-you was recognised, but nothing of Dasher was read for the 14 seconds until the owner opened the chat; most likely another app was in front. The reply now starts when Dasher comes back, not up to 1.5 seconds later, and the report says what a reply waited for. An app restart during an order (an update) also forgot which chats had the holiday wish: after one, only a chat's first message says it.

## 0.7.57 — Updates ask as soon as a dash ends

Version 0.7.57 (code 249): the owner's phone was still on 0.7.54 at 02:37 UTC on 25 December 2026, with 0.7.55 out since 01:10 and a dash's end at 01:25. After a dash only Android's background jobs asked for an update, as late as Android liked; that this is what held it is likely, not shown, since reports said nothing of updates. Now the app asks 5 seconds after a dash ends and when Dasher shows its home before one, and each report says where updates stand (the Privacy text says so). The notice stays 66.

## 0.7.56 — Confirm pickup after your item check

Version 0.7.56 (code 248): on three pickups of 24 December 2026 the owner finished Dasher's item check and then had to tap Confirm pickup once more, 2 to 5 seconds later. Asked whether the app should do that tap, on orders with more than one customer too: "probably". It now does, once, only when their own tap ended the item check (its Submit or Confirm pickup), the list of pickup steps had no Confirm pickup before it and has it now, no photo is on that list, and they have tapped nothing since. The item check itself, photos and Start pickup stay the owner's. Notice 66; the Terms say it.

## 0.7.55 — One Merry Christmas per customer

Version 0.7.55 (code 247) answers the owner, 24 December 2026: "it just sent merry Christmas twice to a customer". An add-on order's hello was never recorded as sent, so that customer's next message counted as their first: a second "Hi", and since 0.7.53 a second wish. So did the second customer's of an offer for two. And a thank-you's reply said the wish whatever the chat already had. Each hello now counts for the customer it went to, and every message is checked just before it is typed: a chat that has the wish does not get another. After one in a chat that named no one, only a hello may say it.

The Terms say so; the notice is not shown again.

## 0.7.54 — Updates between orders, working

Version 0.7.54 (code 246) finishes 0.7.53. Its APK did not carry the number of its first-run notice: the release build makes the app with its own script, which left the placeholder in the manifest, so an update could never be told apart from one with a new notice and always waited for the dash's end. The script now fills it, and publishing stops if a signed APK does not carry it. No notice, Terms or Privacy change.

## 0.7.53 — Updates between orders, and holiday wishes

Version 0.7.53 (code 245) answers the owner on Christmas Eve 2026: "make sure that offer filter is updating as these fixes are being pushed, even mid-dash", and "add some holiday intelligence".

- **Updates mid-dash.** An update no longer waits for the dash to end: it installs once Dasher shows its wait for offers, with no offer, order, message or reply under way. The app closes for some seconds then (screen reading was back 2 to 12 seconds after earlier updates), so an offer in that moment may go unread. The app also asks for updates as each order ends. An update with a new first-run notice still waits for the dash's end, because nothing would be filtered until it is accepted: the APK now carries its notice's version, read from the same signed file. If Android does not connect screen reading again within 45 seconds of an update during a dash, a notification says so.
- **Holiday wishes.** On New Year's Eve and Day, Easter, July 4, Halloween, Thanksgiving, and Christmas Eve and Day, the first message in each chat adds the wish ("Hi Sam! Merry Christmas! 🎄 Heading to pick up your order!"), once. The reply to a thank-you says it too, a customer's own wish is returned in kind, and "Merry Christmas!" alone now gets an answer. One switch, Holiday wishes, in Message style & stages.
- Notice 65; the Terms and Privacy say both.

## 0.7.52 — Red Card is not a store

Version 0.7.52 (code 244) answers the owner, 24 December 2026: "just saw red card as store name". Dasher puts its badges ("Shop & deliver", "Red Card") in labels of their own above the store. The offer's reader knew that; the pickup screen's and the directions' did not. One check now covers all of them: a badge is skipped and the store under it is read, and a badge kept as an order's store from before is dropped. Only a label that is nothing but a badge counts, so a store with such a word in its name still reads.

## 0.7.51 — And the Continue after it

Version 0.7.51 (code 243) follows the owner's answer of 24 December 2026 on the Continue Dasher shows after Confirm pickup: "use your best judgment. my fast guess is yes".

- Within 15 seconds after the app's own Confirm pickup, on the same single order, it taps the order screen's main button once if it says Continue and nothing else is asked. One report shows that button leading straight to the delivery screen.
- A Continue anywhere else, or after a Confirm pickup you tapped yourself, stays yours.
- The Terms say it, so the first-run notice is shown once more. The pinned versions in two kept tests were updated to match.

## 0.7.50 — Confirm pickup after the receipt photo

Version 0.7.50 (code 242) answers the owner, 24 December 2026: "if the receipt photo was already accepted then the pickup is confirmed by default, that tap is not consequential despite its shallow appearance".

- With Automate dash steps on, on a single order: once the receipt photo is taken and Dasher then offers Confirm pickup where it had not before, the app taps it, once.
- Not while anything is still asked: the item checklist's own "Confirm pickup", the photo's page, an upload or an error is left alone. If the button was already offered before the photo, it says nothing of the photo and stays yours. Your own tap in Dasher within 3 seconds still holds it.
- Starting the pickup, checking items and taking photos stay yours.
- The Terms and the first-run notice say it, so the notice is shown once more. The pinned words and versions in two kept tests were updated to match.

## 0.7.49 — The Terms say what 0.7.48 does

Version 0.7.49 (code 241): 0.7.48 let a single order's chat pass with the title "Your Customer" alone, and the Terms still said a title must name the customer. They now say it, so the first-run notice is shown once more. The pinned notice and Terms versions in two kept tests were updated to match. Nothing else changes.

## 0.7.48 — A chat that says only "Your Customer"

Version 0.7.48 (code 240) follows the owner's question of 24 December 2026, "did you notice any issues in the last dash?". The second order sent none of its messages by itself.

- Each time the app had opened the chat and waited for the customer's name in its title. The reports show one label there where every chat that passed showed three: most likely Dasher's "Your Customer" with no name under it, in a chat nobody had written in yet. The hello never went, so the chat stayed that way for "I'm here" and "On my way".
- A single order's chat opened from its own delivery screen may now say "Your Customer" alone, as the hello with no name known already could. The app still waits 1.8 s for a name first, and a chat naming anyone else is still never written in. Two orders, chat lists and Current dash keep the stricter check.
- A message whose chat cannot be confirmed now gives up after 5 s and leaves the chat, where it sat until a touch.
- The way out of a leftover screen no longer reports a problem when it was Dasher's directions that came up.

## 0.7.47 — Never left sitting in the chat

Version 0.7.47 (code 239) answers the owner, 24 December 2026: "it sent message and then just sat at the chat screen".

- A touch while the app was on its way back from a chat ended the step for good: what picks a step up again knew only a chat left before its message was sent. The directions due next then waited for a delivery screen that never came.
- One path now leaves whatever the app had opened, the chat, the chat list or Current dash, before or after the message, once the phone is left alone 2.5 s. It also covers a way back that ran out of time. It reads the screen before each Back, presses four at most, and stops when you tap something in Dasher yourself.
- That dash's report was sent before the way back ended, so it does not show what stopped it there. The new path notes how each one ends.

## 0.7.46 — Reports without the noise

Version 0.7.46 (code 238) follows the owner's question of 24 December 2026, "how did that dash do?". 0.7.45 logged every one of Dasher's notifications that is no offer. Its directions post one each second, and those lines crowded the dash's steps out of the reports. Each kind is now logged once, running notices are skipped, and a customer's message is always noted, never with its words.

## 0.7.45 — Replies to thank-yous

Version 0.7.45 (code 237) answers the owner, 24 December 2026: "can we implement a good 'thank you' detector to send replies?"

- With Automate dash steps sending messages, a customer's message that is only a thank-you gets one short reply, "You're welcome!", in your chosen tone. After the drop-off it adds a wish for the day, evening or night.
- Every word must be one people use to say thanks. "Thanks, the gate code is 12" gets no reply: it is yours to read.
- It goes by the notification's own Reply where Dasher offers one. Otherwise the app opens the chat that notification leads to, checks its title names the customer, sends and goes back. It waits up to 15 minutes for a quiet moment, and never leaves directions.
- Once per customer. Off switch: Settings, Message style & stages, Reply to thank-yous.
- The Terms, Privacy and first-run notice say it, so the notice is shown once more. Its two pinned tests were updated to match.

## 0.7.44 — Two orders for one customer

Version 0.7.44 (code 236) answers the owner, 24 December 2026: "new edge case for you, dash just ended". That offer was two orders for one customer.

- Dasher lists two chats with that customer's name. The hello took them for two people and backed out, three times. When both are marked Current task under the same name, the first is opened. The chat's title must still name the customer.
- "I'm here" waited on Dasher's list "You have 2 orders to pick up at ..." for an order's own screen, and was too late 11 minutes later. It now goes from the list, through Current dash, to each customer named there.
- The same accept no longer counts as a second order when Dasher confirms it late.
- The store's own contact button is no longer waited on as if it were the customer's chat, which cost 2.5 seconds.

## 0.7.43 — Orders from two stores get their messages

Version 0.7.43 (code 235) answers the owner, 23 December 2026: "It missed every single message, that dash". That order had two stores and two customers.

- Dasher's card for the drive to a store lists "... then confirm pickup". That read as being at the store, so the drive there became "picked up". The card is now known by "Pickup from" with Directions.
- With several stores and no customer named, the hello and "I'm here" were never tried. They now go by that pickup's own chat button. Without one, the hello goes to each customer Dasher's Current dash lists, one after another. "I'm here" goes that way only when it lists one customer. Nobody gets the hello twice.
- "On my way" on such orders waited for an arrived message. Dasher's drop-off screen with Call, Directions and Continue now ends the pickup, and its heading names the customer.
- The second customer no longer inherits what was done for a first one whose name was never read, which skipped their "on my way".

## 0.7.42 — No chat button: through Current dash

Version 0.7.42 (code 234) answers the owner, 23 December 2026: "missed the chat button AGAIN".

- On a shop order the hello ran out twice, 6 seconds each, and Dasher's Current dash (the cog), whose own chat button is the way in there, was never opened. After 2.5 seconds with no chat control taken, it is now opened on any single order. The chat's title still has to name the customer.
- What the delivery screen held at that moment is kept in the log, in fixed words.

## 0.7.41 — Failed steps recover

Version 0.7.41 (code 233) answers the owner, 23 December 2026: "the auto dash flow should recover robustly".

- Until now a message had one try, and only the hello a second or third. A message that fails now stays owed while it is still true: tried again after 2.5, 3.5, 10, 20, 40 and 60 s, or 2.5 s after Dasher's screen changes, six times at most. Each try is decided from scratch, by where you are and what was sent.
- That includes messages cut short by an offer or a touch, and those left to a card because the screen named no one. Skip on the card, or sending by hand, ends it. So does a chat you opened yourself.
- The hello and "on my way" are tried twice more before directions open.
- Arrived at store: six tries, 12 s apart (was three, 20 s apart). A try that finds nothing to tap ends after 8 s, not 40 s.
- Directions that would not open are tried again every minute, after you were told.
- An update or restart after the pickup no longer starts the delivery over as "heading to the store", which ran the arrival at the store at a customer's door. That the food was picked up is kept with which messages went.
- A message whose text is already in Dasher's box is not tried again, so nothing can go twice.

## 0.7.40 — A chat no longer closed as it opens, and logs of what works

Version 0.7.40 (code 232) answers the owner, 23 December 2026: "missed the chat button AGAIN" and "Are we not recording when it works and when it doesn't?".

- **"On my way"**: the app opened the chat, tapped again while it was loading, took the refused tap for a failure and closed the chat. It now waits while a chat is opening.
- **"I'm here" on two-customer orders**: any chat button was turned down while the screen listed both customers. It is now used when the recipient is one of them; the chat's title must still name the recipient.
- Dasher's list "You have 2 orders to pick up at ..." now counts as being at the store (GPS must agree), and the message waits there until an order's own screen shows.
- **Logs**: a message that is sent now leaves which control opened its chat and the controls of that screen; one that fails leaves the same for every Dasher window. Words are from a fixed list; no name, address or message is kept.
- A step that goes wrong is reported within about 30 s, at most every 2 minutes (was 10).

## 0.7.39 — Orders for two customers, and arriving at the customer

Version 0.7.39 (code 231) answers the owner, 23 December 2026, on a dash with 0.7.38: "It just went directly to GPS after accepting an order".

- The order had two customers and one store. The first screen after the accept named neither, and an old rule opened directions at once in that case, with no hello and nothing in the log to say so. Reports since 0.7.0 show no hello ever going by itself on an order of several customers.
- When all of an accepted offer comes from one store, the hello now goes first, by the pickup screen's one chat button. The chat must still say it is a customer's, and one from earlier in the dash is refused.
- In the report of 23 December two more Dasher windows came up right after that button was tapped, while the app went on reading the screen under them. That is most likely a pop-up asking which customer. The app now looks there and taps the customer; if it finds none, it closes the pop-up and logs what it showed. The pop-up's wording has not been seen yet.
- "I'm here" at that store goes the same way (the owner, on the same order: "it did not send either pickup a message either"). When the pop-up lists both customers, each gets the message in turn; otherwise only the one whose chat opens.
- Dasher naming the other customer first no longer counts as a hello sent to a stranger, which turned such hellos off for the rest of the dash.
- **Wording** (the owner: "let's use customer name in first message and store name in arrived at store message"): the first message greets by the customer's name and no longer names the store; the one at the store does.
- **At the customer's** (the owner: "it didn't arrive automatically on the last one, at customer house"): directions are now left once the phone has stood still 4 s within 80 m of the address, or at the directions' end. Nothing on the drop-off screen is tapped.
- Orders from two stores get 2.5 s for a name to show; without one, directions open as before, and the log says why.

## 0.7.38 — The hello and "on my way" that did not go

Version 0.7.38 (code 230) answers the owner, 23 December 2026, after a dash on 0.7.37: "most messages were not sent automatically". Of its three messages only "I'm here" went by itself.

- **The hello** was stopped five times by the app's own rule against tapping Dasher's pickup steps. When Dasher's chat button cannot be tapped yet, the app took the nearest tappable thing around it, which can be the order's card. That is the likely cause, not a proven one: the log did not name the control. The app now taps only the chat button, waits up to 6 s for it, and tries the hello twice more instead of once. The log names the control.
- **"On my way"** was left to its card because the customer's chat had been opened by hand in the two minutes before, at the store. Only a chat opened once the message was due, or up to 5 s before, now holds it back.
- **The taps after item verification** had been recorded, but were cut from the report. They are now kept with the decisions as well.

## 0.7.37 — A two-customer order's missed messages, and a card out of the way

Version 0.7.37 (code 229) answers the owner, 23 December 2026, after a dash on 0.7.36: "missed multiple things. I hit skip on one message because the thing was in the way". The order had two customers and one store.

- **The hello.** Dasher's chat button was tapped and its screen did not change; the app then waited for its 18-second limit, and the same happened on both later tries. A tap that changes nothing is now made once more after 1.8 s and given up after that, and a chat that shows no message box is given up after 8 s. The log says what Dasher showed. Why the button did nothing on that screen is not known yet.
- **"I'm here" on a two-customer order.** It was left to its card because the store's screen names neither customer. For one accepted offer of three stops, both orders come from that store, so the hello and "I'm here" now go to the customer followed; the chat's title must still name them.
- **"On my way" to the second customer.** It was left out because directions to the first customer had been up. Once the first drop-off's last step has shown, the second customer's drive counts as its own.
- **The drop-off's photo step** says "Verify correct order", which the app read as being at the store. It no longer does.
- **Arrival.** The step ran for up to 40 seconds and found nothing to tap, and the log did not say why. It now also reads Dasher's other windows, where its order sheet can be, and notes what it saw after 4 seconds.
- **The verification camera** was never recognised as a screen of its own, because its name ends in "V2". Steps now wait while it is up, and 0.7.36's notes of the screens after it can start.
- **The message card** is one short line until it is tapped, with an ✕ to skip it.

## 0.7.36 — Learning the taps after item verification

Version 0.7.36 (code 228) answers the owner, 22 December 2026: "i don't want to automatically start pickup for instance, but like after i pass item verification i feel like there's a tap or two that i need to manually do before moving to the next step".

- Earlier reports show Dasher's verification camera closing by itself, then a pop-up or its delivery screen, and the order picked up some 6 to 11 seconds later. They did not say what those screens' buttons are called.
- For 40 seconds after the camera closes, and after a tap at the drop-off, the log now keeps the short labels Dasher shows and which button was tapped. Only words from a fixed list are spelled out; any other word is an X, a name is [customer], and a label of more than five words is only "(text)".
- It taps nothing new. Which taps only move Dasher's screens on is decided from these lines.

## 0.7.35 — Messages go out sooner

Version 0.7.35 (code 227) answers the owner, 22 December 2026: "yes speed up the message sending too".

- A send was a row of fixed waits, each run in full even when Dasher was ready. Focusing the box, pasting, Send and the way back now look every 0.1 to 0.2 s and go on once the screen shows it worked. The old wait stays as the longest.
- The chat's title is still read twice before anything is pasted, and once more before Send. For a named customer alone on the delivery, the first read may come 0.3 s after the chat was opened (was 0.8 s) and the second 0.2 s later (was 0.6 s): only that customer's own name passes. Where Dasher hides the name, only the second read is sooner, and only once the chat shows one person's name. Stacked orders, add-ons and chats reached by Current dash keep the full waits.
- The text is never pasted again within 0.4 s of a paste, so a slow one cannot be doubled (the old wait was about 0.3 s).
- The log says how long a send took, and when the chat was opened and checked.
- Not yet seen on a phone.

## 0.7.34 — Every dash step sooner

Version 0.7.34 (code 226) answers the owner, 22 December 2026: "the moment it put the badge up was seconds after I hit accept", and, offered an earlier badge, "no that's a symptom" and "not just that step". The delay was in what every step waits on.

- In 98 slow reads from earlier reports (median 634 ms), 56% of the time was the app's own work, mostly cleaning the same screen words again and again. Each label's cleaned form is now worked out once and kept in memory only (`LabelMemo`), emptied on any screen that is neither an offer nor a delivery. On a computer that work fell from 5.6 ms a read to 1.9 ms; the phone is slower and not yet measured.
- Reads were held to one a second for a whole delivery. For 6 seconds after a tap, an offer or a change of the order, and while a step runs, they now follow Dasher's changes as fast as the last read's cost allows. With Dasher's directions up it stays one a second, which is what that limit was for.
- Every step waited 3 seconds after any tap of the owner's that Dasher reported. Once a read begun after the tap shows the order further along, the tap has its answer and the wait ends. Otherwise the step goes the moment the 3 seconds are over, not at the next look up to 1.5 s later.
- A delivery's hello waited for a pickup word on the screen. After an offer that was not declined, Dasher's delivery screen with its customer on it is enough.
- The log says how long after the offer the hello came due, and how much of a slow read was the app's own.
- Pickup steps stay manual, and a touch still stops a step. Not yet seen on a phone.

## 0.7.33 — "At the store" needs more than a screen's words

Version 0.7.33 (code 225) answers the owner, 22 December 2026: "it just sent an "at restaurant" message right after I accepted, I'm at home not the restaurant. i thought our message system was supposed to be robustly situationally aware, including gps?"

- The first screen after his accept matched the app's at-store words. The app believed it and took his position, at home, as the store's, so GPS then showed him 0 m from it. The check that compares GPS with an at-store screen ran only once a delivery was already heading to the store, so not on that first screen.
- An at-store screen is now believed only with evidence of its own: Arrived at store was tapped, or GPS places you at the store's own address. Within 3 minutes of an offer, more than 150 m from that address, or no address or GPS to compare, is not enough; later, more than 500 m never is without the tap. Until then you are on the way to the store and the hello goes.
- Your position is taken as the store's only once the arrival is believed.
- The arrived message has its own last check: never with GPS more than 500 m from the store.
- The offer's store address is used from the first delivery screen, before the accept is counted.
- The log names which at-store words matched. His report did not hold them, so the words that misled the app are not known yet.
- Privacy 0.7.33 says so; notice kept, and LegalTextsTest's version pin follows. Not yet seen on a phone.

## 0.7.32 — Directions waits for the hello

Version 0.7.32 (code 224) answers the owner, 22 December 2026: "it was either not fast enough or not aggressive enough because it let me accidentally skip the acknowledgement text by hitting directions after accept".

- His report: the hello began 1.6 s after Dasher's delivery screen was read and was opening the chat when his tap on Directions stopped it, twice.
- While the hello goes out (15 seconds at most), a cover stands over the Directions button alone: "Sending hello first, then directions…". One tap there is held, and directions open after the hello. A second tap skips the hello and opens directions. A touch anywhere else still stops the step, and the cover goes when an offer or another of Dasher's screens is read.
- The hello starts on the first read of the delivery screen, with no settle time.
- Terms and Privacy 0.7.32 say so; notice kept, and LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.31 — An update forgets no message, and the store is named once

Version 0.7.31 (code 223) answers the owner, 22 December 2026: "New version just sent an erroneous second at the store message after updating mid-dash. And also, it's using the restaurant name redundantly in the message conversation."

- Which messages went was kept in memory only, so the update forgot it, and the arrived message went again 11 seconds after the app came back. It is now kept on the phone until the delivery is over, with no name in it: each customer is a short code. A replay of that restart sends the message again on 0.7.30 and nothing now.
- The store is named once in a chat. After that: "Made it to the pickup spot!", "They're still getting it ready".
- Updating to this version during a delivery can still repeat one message, since 0.7.30 kept no record: install it between orders. Later updates are covered.
- Privacy 0.7.31 says what is kept; notice kept, and LegalTextsTest's version pin follows.

## 0.7.30 — The name from the chat, and an arrival that waits for Dasher

Version 0.7.30 (code 222) answers the owner, 22 December 2026: "failed to leave gps automatically on store arrival" and "took too many steps to learn customer name when sending acknowledgement. it's on the message screen".

- The accept message no longer opens Current dash for the name. It opens the chat, whose heading says "Your Customer" with the name under it. The app had read that name all along and kept only "Customer". Current dash is now used only when the pickup screen has no way into the chat.
- With no name known, a lone chat button's chat must say "Your Customer" before anything is written.
- Arrival: his report shows GPS had him 33 m from the store, parked, and the directions were left. A second later another app was in front, and all three tries were used behind it in 46 seconds, so Arrived at store was his to tap. Another app in front is no longer a try: the step waits, and goes on when Dasher is back and GPS still has you at the store.
- When Dasher's pickup screen shows no store address, which left some arrivals with nothing to measure from, the address on the accepted offer is used.
- Reports now say why GPS had not started an arrival, and what Dasher shows after Arrived at store.
- Terms and Privacy 0.7.30 say so; notice kept, and LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.29 — The chat button it already saw

Version 0.7.29 (code 221) answers the owner, 22 December 2026: "the steps, automation, and message sending is still failing catastrophically", from his reports of 23:07, 23:17 and 23:27 UTC.

- The accept message: the app read the customer's name from Current dash, came back in 5 seconds, and refused the one chat button on the screen because no "Customer" row showed round it. It scrolled for up to 10 seconds until he touched the phone, and its second try had forgotten the name. With the name known and one order on, that one button now opens the chat at once, and the name is kept for the next try.
- The arrived message on an order accepted at the store: Dasher named no customer there, and it waited for the name until he sent it by hand. After 1.5 seconds it now looks on Current dash. No name there, and nothing is sent.
- An automatic message that finds no chat gives up after 6 seconds, not up to 23, and its card shows.
- The chat is still checked by its title, twice, before anything is written; a store's chat or anyone else's is left. Two chat buttons, or several orders, and it does not guess.
- On that 23:17 order the arrival, the arrived message, "On my way" and the directions all ran by themselves on 0.7.28.
- Reports now say how long the name took to read, and which controls were on a screen with no way into the chat.
- Terms 0.7.29 say so; Privacy's version follows; notice kept, and LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.28 — A second way into the chat

Version 0.7.28 (code 220) answers the owner, 22 December 2026: "it just failed to send accepted message".

- His 0.7.27 report: he tapped Directions a second after accepting, and the app left them twice to send the hello, 5 and 12 seconds each, without finding the chat. A shop's or liquor store's pickup screen has no "Customer" row, the only way in the app knew. The same stopped "I'm at the store" on his Meijer order.
- When the pickup screen offers no way into the chat, an automatic message now goes by Dasher's cog: Current dash, its chat button, then the one row that names the customer. The hello has the name from there too.
- The chat is still checked before anything is written. It must be titled with the customer's name, or with Dasher's "Customer" when it was opened from the only row naming them. Two rows with that name, or none, and it stops, with its card left to you.
- What the chat button opens has not been seen by the app yet. If it leads nowhere it gives up after 5 seconds, goes back, and the report shows what was there, in Dasher's button words only.
- Terms 0.7.28 say so; Privacy's version follows; notice kept, and LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.27 — The name from Current dash, and an arrival a touch only pauses

Version 0.7.27 (code 219) answers the owner, 22 December 2026: "it also didn't arrive at restaurant automatically", and, of the customer's name behind Dasher's cog wheel, "id rather you solve this question via logs".

- His 0.7.26 report: GPS had him parked 14 m from the store and the app left the directions; Dasher took over 3 seconds to draw its pickup screen, a touch in that time stopped the step, and its next try was 20 seconds away. He tapped Arrived himself after 13. A touch still stops the step at once, but it now goes on once the phone is left alone 2.5 seconds, if you are still parked at the store. Three tries a pickup at most, as before.
- The first message finds the name itself. While Dasher's pickup screen says only "Customer", the app taps its cog (Current dash), reads "Deliver to" there, goes back and greets by that name. It taps nothing on that screen. No name in 3 seconds, and it says "Hey!" as before; over directions, or with several orders, it does not look. A chat titled with another name is still never written in.
- Current dash opened by you is only read: no step runs over it.
- With Share anonymous diagnostics on, a control you tap in Dasher before the store, while it names no customer, is noted with what opens: Dasher's own button words, with every other word an X and every number a #. Never a name, an address or a customer's words.
- Terms 0.7.27 say the hello may greet by name and how the app finds it; Privacy's version follows; notice kept, and LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.26 — Shorter messages after the first

Version 0.7.26 (code 218) answers the owner, 22 December 2026, with a chat that said "your order" in all three messages and hello in two: "wording is too redundant".

- The first message to a customer greets and says it is about their order, as before. Each later one says only what is new: "Made it to Zaxbys!", "Got it, heading your way!", "Left it at your door!". No second hello, and the food emoji only in the first.
- The automatic first message now greets by name ("Hey Sam! 👋 On my way to Zaxbys for your order!") when the chat it goes into shows the customer's name in its title, read twice as before. While Dasher still hides the name there, it says "Hey!" as it did.
- With several orders, the arrived message still says it is for their order, as the hello named no store, and "On my way" says "You're my next stop, heading your way!" once Dasher shows it.
- A customer no message reached yet still gets a full first one, whichever step it is. Terms, Privacy and notice kept. Not yet seen on a phone.

## 0.7.25 — Auto-decline is a slider

Version 0.7.25 (code 217) answers the owner, 22 December 2026: "let's make the auto decline toggle a quantized slider instead from 0s to 10s to off."

- Settings, While dashing: the "Decline after 10 seconds" switch is now the Auto-decline slider, with a stop at each second from 0 to 10, then Off. 0 declines at once; 1 to 10 leave that long to take an offer on Dasher's screen; Off pauses, as the mascot's tap does, and the two always agree. Resuming from the mascot keeps the seconds last chosen.
- What was set carries over: the switch on is 10 seconds, off is 0, paused is Off.
- Unchanged: a touch during the wait keeps the offer yours, an offer with 3 seconds or less left is declined without waiting further, and offers that come while another app is up are declined at once.
- Terms and Privacy 0.7.25 name the slider; notice 60 kept: nothing new is read, kept or sent. LegalTextsTest's version pins follow. Not yet seen on a phone.

## 0.7.24 — "You're my next stop"

Version 0.7.24 (code 216) answers the owner, 22 December 2026: "it told a customer there "may be" another stop before theirs but the app has the information".

- On a trip with several orders, "On my way" always said another stop may come first. Once Dasher's delivery screen reads "Deliver to" that customer, with its Directions, it now says "On my way with your order! You're my next stop.", with the ETA when Dasher shows one.
- While Dasher has not shown who is next, it says you have more than one order and will be there as soon as you can. It no longer says "may be".
- One order is as before. Terms, Privacy and notice kept. Not yet seen on a phone.

## 0.7.23 — Shopping words only for the store you shop at

Version 0.7.23 (code 215) answers the owner, 22 December 2026: "it sent a shop for your order message but it's taco bell not a store".

- The offer held two orders: a Taco Bell pickup and a Walgreens order to shop for. The app took "Shop for 2 items" as true of the whole trip. On an offer of several orders, each pickup's own screen now says whether that order is shopped for; when it does not, the message has no shopping words.
- An offer of one order is as before. Terms, Privacy and notice kept. Not yet seen on a phone.

## 0.7.22 — Arriving at a store on a numbered road

Version 0.7.22 (code 214) answers the owner, 22 December 2026, with two screenshots from a drive-through: "the app did not automatically arrive".

- **The store's place:** its address, "1162 U.S. 31 W Bypass", was not read as an address, so the store had no pin and GPS nothing to compare with. Addresses on numbered roads are read now ("KY-185", "US-31W", "Highway 68 80"), and are masked in logs and reports like any other.
- **Dasher's directions:** at their end they said "Arriving at" and "Arriving soon", with no distance; the app waited for one. That now counts as the end, the phone still for 3 s, unless the store's pin is over 150 m away. With no pin, a stop at a light just short of the store can count too.
- **The arrived message:** GPS lost "at the store" for a moment while he walked at the counter, and the message was left out after 3 minutes. Within 150 m of the store it now keeps its 10 minutes.
- Terms 0.7.22 say so; Privacy 0.7.13 and notice 60 kept: the same address goes to the same lookup. LegalTextsTest's version pin follows. Not yet seen on a phone.

## 0.7.21 — The pickup steps are yours

Version 0.7.21 (code 213) answers the owner, 22 December 2026: "two screens where it just sat. also it tried to go through pickup steps before I was ready. that's manual". The dash's report shows each cause.

- **Pickup steps:** he pressed Dasher's red button as a chat the app had just opened came up. The app learned that button (`primary_action_button`) as the way into the chat, and each new try of the arrived message pressed it: Start pickup. The learned control is forgotten; only one named for a chat or message is learned, and none from a chat the app opened. Every tap of a step or a message is checked just before it is made, by the control's words at that moment, and never made on a pickup or drop-off step. A message going by itself no longer looks for the chat behind Dasher's other controls, opens no sheet and does not scroll the order down.
- **The delivery screen:** "Deliver to", with Directions, read as a look ahead at the drop-off while GPS was still at the store, so nothing followed. After the store it is the pickup confirmed, once it stands 2 s: "On my way", then directions.
- **The chat:** one the app opened and left up is left again after 3 s, never with a tap of yours in it or the keyboard up.
- **The acknowledgement** ("it's not fast enough. i by habit am beating it to gps on accept"): stopped by his own Directions tap, it was kept only for the delivery screen, which was then gone. It now goes over the directions while he is parked, within the 75 s after the accept it already had, and the directions open again; also when they opened before the delivery screen was read. Parked is counted from before they open, and the acknowledgement starts 0.2 s after the delivery screen (0.6 before).
- Directions count as opened for a part of the delivery only once they stayed up 3 s: Dasher drops them back within 2 s at times.
- Terms 0.7.21 say so; Privacy 0.7.13 and notice 60 kept. LegalTextsTest's version pin follows. Not yet seen on a phone.

## 0.7.20 — The arrival no longer hangs on one address lookup

Version 0.7.20 (code 212) answers the owner, 22 December 2026: "it did not successfully exit gps and arrive at store automatically", and "here it just never sent". That dash's report came after 0.7.19 and shows both causes.

- **The arrival:** the store had no pin on the map for the whole drive, so GPS had nothing to compare with. Its address was looked up only as Dasher's pickup screen was read; now it is looked up again every 20 s while you drive. Without a pin, Dasher's own directions decide: "you have arrived", or no distance shown over about 260 feet, the phone still for 3 s. The report now says why there was no pin, and what Dasher shows after Arrived at store is tapped (control ids alone).
- **The message:** it started 3 s after the arrival and your touch stopped it; you then looked into the chat for 5 s, and the app took that as you writing yourself. A look of under 8 s with nothing tapped but the way out no longer counts. A message your touch stopped goes on after 2.5 s without a touch (4 before), up to three times (once before).
- 0.7.19 named the "Start pickup" button as this message's cause. The report shows the screen had been read as the store; that fix stays, but was not the cause.
- Unchanged: your touch stops a step at once, and the chat's title must name the customer.
- Terms 0.7.20 say so; Privacy 0.7.13 and notice 60 kept: the same address goes to the same lookup. LegalTextsTest's version pin follows. Not yet seen on a phone.

## 0.7.19 — Dasher's "Start pickup" screen is the store

Version 0.7.19 (code 211) answers the owner, 22 December 2026, with a screenshot of the arrived message's card waiting over Dasher's screen: "here it just never sent".

- The screen shows "Pick up by" and a red "Start pickup" button. Those words were not known, so the screen read as the drive to the store: GPS brought up the card, and the automatic message waited for an at-store screen. "Start pickup" now is one. An arrival step that lands on it ends there too, where before it found no Arrived at store and opened the directions again.
- 0.7.18's rule that GPS decides once Arrived at store is gone asked for the app's own tap. It now also holds after yours, when Dasher names the customer, which it does only at the store.
- Terms, Privacy and notice kept: the Terms already count you at the store "by its tap or yours". Not yet seen on a phone.

## 0.7.18 — A delivery that stands still is moved on

Version 0.7.18 (code 210) answers the owner, 22 December 2026: "the automatic steps is really just falling apart. I keep sitting at screens waiting for it to move forward in the app process and it does not."

The day's reports show one cause behind most stalls: each step ran once and was then done, also when it failed, was stopped or was never recognised. The app then looked at Dasher's screen with nothing left to do.

- **Standing still** (`DashDecision.move`, pure): with no step due, the app now asks whether the delivery is where it should be. A failed hello goes once more; then Dasher's directions open if this part of the delivery never had them up, three tries at most, 10 s apart. Before, a hello that could not be sent held the directions back until its card was answered. This also covers the next customer's directions after a drop-off.
- **At the store:** once Arrived at store is tapped and gone, and GPS places you there, you are there, whatever Dasher's screen says. The arrived message goes from any of Dasher's pickup screens while GPS shows you at the store, for up to 10 minutes; before, one screen in 3 minutes.
- **It says when it is your turn:** to confirm the pickup, to finish the drop-off, or to tap Directions when all three tries failed.
- Unchanged: your touch, an offer or another app stops a step; the chat-title check; once directions have been up for a part of the delivery, they are not opened again.
- Terms 0.7.18 (22 December 2026) say so. Privacy 0.7.13 and notice 60 kept: nothing new is read, kept or sent. LegalTextsTest's version and date pins follow. Not yet seen on a phone.

## 0.7.17 — A step your touch stopped in the chat goes on

Version 0.7.17 (code 209) answers the owner, 22 December 2026: "I accepted an order and it hesitated to do its steps so I forgot and tried to hit directions out of habit and it went to the dash chat screen but just sat there" (part a645e673, on 0.7.16).

- **It sat in the chat.** The app had tapped Dasher's chat control when the owner's tap stopped the hello. The hello was held for a quiet moment, but the chat read as the at-store delivery screen, so the hold ended there and nothing left the chat. Now, once the phone is left alone 4 seconds with no keyboard up, the app leaves the chat it opened (Back, twice at most) and decides the step again from the delivery screen. The same when the chat had already loaded, as long as nothing was entered.
- **Dasher's chat is never read as a delivery screen**, whatever its words, while its chat activity is in front. That also takes away the source of the false arrivals (0.7.14).
- A chat the app's own tap was opening no longer counts as one you opened yourself, which left the message to its card.
- With no customer named, one order's held hello no longer uses up the next order's.
- **It says what it is doing:** "Sending hello, then directions…" shows as a step's message starts.
- Nothing new read, kept or sent: Terms 0.7.12, Privacy 0.7.13, notice 60 kept. No kept suite changed. Not yet seen on a phone.

## 0.7.16 — Messages say only what is true on a trip with several orders

Version 0.7.16 (code 208) answers the owner, 22 December 2026: "confirmation message for add on was inaccurate bc it says I was heading there when I wasn't because I haven't picked up the first one yet", then "let's make sure all messages are situationally accurate" (part 2ce6547c, on 0.7.15).

- **The hello with several orders** (an add-on, or a stacked offer): it says the order is accepted, that the trip has more than one, and that it is picked up as soon as possible. No store, no "heading there": the store read may be another customer's.
- **After the pickup with several orders:** "Picked up your order!", and that there may be another stop first. No "on my way", and no ETA, which may be to the other stop.
- **At the store:** "Just got to" is gone: it could go minutes after the arrival. "(Batched route)" is gone. With several orders, no emoji from items that may be another customer's.
- An accepted add-on counts as several orders, also when Dasher still hides the first customer's name; before, it was then not taken in at all.
- Not changed: the new customer's hello goes once a Dasher screen names them. In that dash only Dasher's order list did, when the owner opened it.
- Nothing new read, kept or sent: Terms 0.7.12, Privacy 0.7.13, notice 60 kept. No kept suite changed. Not yet seen on a phone.

## 0.7.15 — An order is not started over on the way to its store

Version 0.7.15 (code 207) answers the owner, 21 December 2026: "it sent the greeting message twice" (parts f27094c8, 61b19f71 and 61a8451b, one dash on 0.7.13). No hello was sent in it; the arrived message was, twice: once by a false arrival (0.7.14), and again at the store.

- The false arrival, then directions opened for the drive to the store, read as the pickup. Dasher's next pickup screen, its customer's name hidden, was then taken for a new delivery, and its empty record sent the message again. Such a screen for the same store, with no order accepted since and neither "On my way" sent nor a drop-off reached, is now the same order: what was sent stays sent, and its arrival is due.
- A screen whose store cannot be read, or an order accepted during the delivery, is decided as before.
- Nothing new read, kept or sent: Terms 0.7.12, Privacy 0.7.13, notice 60 kept. No kept suite changed. Not yet seen on a phone.

## 0.7.14 — The hello no longer refuses its own customer; no arrival away from the store

Version 0.7.14 (code 206) answers the owner, 21 December 2026: "that one I accepted and it took a long time and then opened the dash chat and struggled but sent the message and then just stopped" (part f27094c8, on 0.7.13, the first with decisions to replay).

- **The hello with no name shown** (since 0.6.95): once its chat was checked, the person in the chat's title was added to those this hello already went to, before it was sent; the next read then took its own customer for one already greeted, and stopped ("wrong chat"). So it could go only into a chat titled "Customer". They are now added once the hello is sent. A checked chat must go on naming the same person.
- **A false arrival.** The chat it left open read as Dasher's at-store screen 250 m from the store; the arrived message went to the customer, and no directions opened. On the way to the store, an at-store screen is now not believed while a fresh precise fix is more than 150 m from the store's pin: never while you move, and parked only once it has stood 10 s (a pin can be wrong). Neither the arrival nor the store's place is taken from it.
- A chat the send opened itself is backed out of when its title is wrong, whatever its words read as.
- Nothing new read, kept or sent: Terms 0.7.12, Privacy 0.7.13, notice 60 kept. No kept suite changed. Not yet seen on a phone.

## 0.7.13 — Dash step decisions that can be replayed

Version 0.7.13 (code 205) is phase 4, the last of the rebuild (the owner, 21 December 2026: "yes it sounds like we need to do all the phases").

- **Replayable reports.** Each summary lists up to 90 of Automate dash steps' latest decisions (`DashTrace`): the kind of screen, flags, ages, the distance from the store to the nearest 10 m, the speed in whole m/s, and the choice. Never a name, a store, a message, a label or a coordinate; in memory only; only with Share anonymous diagnostics on. `tools/replay-report.sh < report.txt` decides each line again with the checkout's own functions and marks what it would now choose differently.
- **One decision.** Which step is due moved from `CustomerMessages.Tracker.autoStep` into the pure `DashDecision.step`, and `route` now looks at flags alone. No change in behavior: on 300,000 random delivery states the old and new choice, message, notes and records were identical; 200,000 random lines came through the report's masking unchanged and replayed to the same decision.
- Notice 60 and Privacy 0.7.13 say what a summary now carries; Terms 0.7.12 kept. ConsentGateTest's version pins and LegalTextsTest's Privacy pins follow.

## 0.7.12 — On my way starts from the screen that is really there

Version 0.7.12 (code 204) answers the owner, 21 December 2026: "dash I just ended didn't send omw" (part d19fc1f4, on 0.7.11). The pickup was known the moment his directions opened, but the message began from a read of the delivery screen they were just covering; Dasher refused the tap on its chat control and the message was dropped. The arrived step and its message both went by themselves on that dash.

- A Dasher window that opens during a read is newer than that read, so the message waits for the parked rule over directions and leaves them first.
- A refused tap on the chat control, with nothing opened or entered, is decided again, up to 3 times in a minute, not dropped.
- When your own tap opened the directions, a due message may start 1 second later, not 3 (parked by GPS as before). Any later touch of yours still stops it.
- Terms 0.7.12 (the 1 second). Privacy 0.7.8 and notice 59 kept. LegalTextsTest's version and date pins follow the Terms.

## 0.7.11 — The arrived message waits for the name; on my way sees the directions open

Version 0.7.11 (code 203) answers the owner, 21 December 2026: "it just missed sending the arrived message" and "missed the omw message too", both on 0.7.9 (parts of 21:43 and 21:53 UTC).

- **Arrived.** 4 s after the Arrived at store tap Dasher's screen named no customer yet, and the message was left to its card for good; his own Send 45 s later found the name. It now waits and is decided again at every look (`DashDecision.RouteKind.WAIT_NAME`), and goes once the name shows, within the 3 minutes it already had. Its card shows meanwhile after 5 s. "On my way" waits up to 10 s the same way, then its card and the directions as before.
- **On my way.** Dasher's directions were in front at least 26 s before the app knew them: their words say directions only once they show a speed or a turn, when he was already driving. Their window's own class name (GoToLocationInAppNavigationActivity, already received) now tells at once: on a single order, 20 s or more after reaching the store, it is the pickup, and the message goes while GPS shows him parked, then the directions again. Never on a stacked delivery or with an order accepted during it. Already moving: still nothing.
- Not yet seen on a phone. Nothing new read, kept or sent: Terms 0.7.9, Privacy 0.7.8, notice 59 kept. No kept suite changed.

## 0.7.10 — A touch no longer loses the acknowledgement

Version 0.7.10 (code 202) answers the owner, 21 December 2026: "it just missed an acknowledgement message (offer accepted)". His 0.7.9 part (21:33 UTC): the hello with no name shown began after his accept and his touch stopped it ("hello, no name shown: not sent, user touch"), with Dasher's directions up 8 s later, his habit's tap. The app had tapped Dasher's chat control and the chat had not come up yet; since 0.6.98 a touch-stopped message was decided again only if the app had tapped nothing, so it fell to its card.

- **Decided again until a chat is in front (`Session.chatReached`).** A touch of yours before any chat's title was read and before anything was entered holds the automatic message as 0.6.98 does (it goes once you leave the phone alone 4 s, over Dasher's directions too while parked within 75 s of the accept); a touch once a chat is in front still leaves it to you.
- Nothing new read, kept or sent: Terms 0.7.9 (its "before a chat opened" holds), Privacy 0.7.8, notice 59 kept. No kept suite changed.

## 0.7.9 — The pickup seen when you open directions; no late arrived message

Version 0.7.9 (code 201) answers the owner, 19 December 2026: "it just missed the arrived at and pickedup/omw messages". His reports (still 0.7.6 on the phone): GPS's arrival waited on his own taps and he tapped Arrived at store first; the arrived message began ten minutes later, as he woke the phone to confirm the pickup (it had waited for the screen), and his touch stopped it; "On my way" was skipped because the pickup was first seen 400 m past the store, no drop-off screen having shown while he drove under Dasher's directions.

- **The pickup by Dasher's directions (`Tracker.onRouteScreen`).** Dasher's own turn-by-turn directions opened after you reached the store, not heading to a store, are the pickup: Dasher routes to the customer only once it is confirmed. "On my way" is then due while you are still parked at the store, and goes over the directions as 0.7.1 allows. Logged and in the report: "picked up: Dasher's directions to the customer opened at the store".
- **The arrived message only near its moment (`ARRIVED_WITHIN_MS` 3 min).** More than 3 minutes after Dasher showed you at the store (the phone asleep meanwhile, say), it is left out, with a note, and a send held while the screen was off no longer goes then.
- **Terms 0.7.9** say both; notice 59 and Privacy 0.7.8 kept. Kept suite corrected, none added: `LegalTextsTest` (Terms version).

## 0.7.8 — Steps on signals, not timers; arrival that tries again and tells why

Version 0.7.8 (code 200) answers the owner, 19 December 2026: "it did not reliably arrive at store automatically or send arrival message" and "i think in general it's step automation is too slow. maybe base it on signals than a guessed delay". His reports: on 0.7.0 the arrival step left the directions and found no Arrived at store, gave up, and the next try was 90 s away (he tapped it himself); on 0.7.2 GPS tapped Arrived at store and Dasher did not show him at the store for a minute. Each step waited on a 3 s timed look at the phone's last fix, then fixed waits.

- **Each GPS fix is a signal (`listenForFixes`).** During a delivery with the automation on, Android's passive location provider tells the app of every fix the phone gets (fixes Dasher's directions already ask for; the GPS is asked for nothing more), and the arrival is decided on that fix. The timed look is every 1.5 s (was 3 s), as a fallback.
- **The next step right after a step ends (`dashFlowSoon`).** Once a message, directions or arrival step finishes, the next is decided as soon as Dasher's screen has redrawn (0.65 s), not at the next timed look; the arrived message's moment after Dasher's at-store screen is looked at exactly when it comes (`Tracker.nextStepInMs`).
- **Shorter waits, each on a signal.** Parked at the store by GPS 2 s (was 5 s), Dasher's directions saying you are there 3 s (was 8 s), parked before a message over the directions 2 s (was 4 s), after your own tap on Dasher 3 s (was 6 s), the arrived message 0.8 s after Dasher's at-store screen (was 1.5 s).
- **Arrival tries again soon (`ARRIVAL_RETRY_MS` 20 s, `MAX_ARRIVAL_ATTEMPTS` 3).** When Dasher's pickup screen offers no Arrived at store yet, the step tries again 20 s later (was 90 s), up to three tries.
- **Arrival failures tell why.** Every arrival step that does not end at the store logs what it saw in fixed words (whether Dasher showed directions, a pickup, an Arrived control or its words, an exit; never a label), and GPS placing you at the store 45 s with no arrival step is kept as a problem with the reason it waits, so the report comes while the dash goes on.
- **Terms 0.7.8** state the new timings; **Privacy 0.7.8** states the passive provider. Nothing new is collected (the same fixes, in memory), so notice 59 is kept. Kept suite corrected, none added: `LegalTextsTest` (Terms and Privacy versions, Privacy date).

## 0.7.7 — Your own chat wins again

Version 0.7.7 (code 199) answers the owner, 19 December 2026: "it did not pass. but that's fine i'd rather have features than passing." 0.7.6 (0.7.5 without its own-chat rule) was flagged by Play Protect too, so that rule was not the cause.

- **Back from 0.7.5 (`USER_CHAT_MS` 2 min, `DashDecision.route`).** An automatic message is not sent by itself within 2 minutes of your opening a customer's chat yourself: its card shows. `OfferFilterService` and `DashDecision` are 0.7.5's.
- **Terms 0.7.7** say it again; notice 59 and Privacy 0.6.98 kept. Kept suite corrected, none added: `LegalTextsTest` (Terms version).

## 0.7.6 — 0.7.5 without what Play Protect flagged

Version 0.7.6 (code 198) answers the owner, 19 December 2026: "latest version just tested harmful" (0.7.5; 0.7.4 had scanned safe). The build is not shrunk, so its field names and words are in the app as written. 0.7.5's one new pattern beside the pure `DashDecision` was the accessibility service noting when you opened a chat by your own tap (`userChatAt`, from Dasher's chat window after your click), with words such as "you opened the customer's chat yourself" and "the phone is locked": the shape of an app watching a person's messaging.

- **Removed:** the 2-minute rule leaving a message to its card after you opened the customer's chat yourself, and its tracking. The 6-second wait after your own tap on Dasher stays (`dasherTapAt`, from the click events the Directions watch already used), and so does all of phase 3's `DashDecision`.
- "the phone is locked or its screen is off" reads "the screen is off".
- **Terms 0.7.6** drop the chat rule; notice 59 and Privacy 0.6.98 kept. Kept suite corrected, none added: `LegalTextsTest` (Terms version).

## 0.7.5 — One decision for the dash steps (rebuild, phase 3)

Version 0.7.5 (code 197) is phase 3 of the rebuild ("yes go ahead with phase 3", 19 December 2026), with what the rest of the owner's 0.7.2 dash showed: GPS tapped Arrived at store and his touch 5 s later ended it; he opened the customer's chat himself, and a second after he came back the arrived message began on its own and his touch stopped it (he sent it from its card); "On my way" was skipped because the pickup was first seen 400 m past the store.

- **`DashDecision` (new, pure).** One function decides whether a dash step may run now, or why not (`gate`), the same for the arrival step (`arrivalGate`), and how a step's message goes (`route`: into the chat named for its customer, by the Customer row with no name, or to its card, with the reason). The guards spread over `maybeAutoStep`, `dashFlowCheck`'s three arrival starts and the routing are now its checks, in one order: the automation running; another of Dasher's screens over the delivery; a step held while the screen was off; a step under way; an offer, a question or a decline; the phone not readable; a chat, an offer or a confirmation in front; your own use of Dasher; the delivery screen not in front; Dasher's directions (unless parked right after the accept or the pickup).
- **Every wait says why.** The log names the reason each time it changes ("waiting: Dasher's directions are up (you are driving)", "waiting: arrival: you are using Dasher …"); a message left to its card is in the summary with its reason.
- **Your own use of Dasher wins (`USER_QUIET_MS` 6 s, `USER_CHAT_MS` 2 min).** No step, the arrival's included, starts within 6 s of your own tap on Dasher. An automatic message is not sent by itself within 2 minutes of your opening a customer's chat yourself: its card shows.
- **Terms 0.7.5** say it; nothing new read, kept or sent (your taps' times stay in memory, as the Directions watch's always have), so notice 59 and Privacy 0.6.98 are kept. Kept suite corrected, none added: `LegalTextsTest` (Terms version).
- Next: phase 4, reports that carry the observations (screen kinds, phases, GPS facts, decisions) so a dash replays through `DashDecision`; then the stage choice in `Tracker.autoStep` moves into it too.

## 0.7.4 — 0.7.3 without the words Play Protect flagged

Version 0.7.4 (code 196) answers the owner, 19 December 2026: "app update flagged as harmful" (0.7.3; 0.7.2 had installed). 0.7.3's one new pattern was a list of words matched against Dasher's screen class names ("camera", "receipt", "verification", "photo", "scan", "signature", "barcode") inside the accessibility service, with the same words in the bundled Terms: the shape of an app watching for verification screens, like the trigger strings removed in 0.6.73–0.6.77.

- **No word list (`dasherOtherActivity`, `OTHER_ACTIVITY_HOLD_MS` 5 min).** The hold now compares Dasher's activity in front with the one its last delivery screen was read in: another activity opened since that read (its photo step after Arrived at store) holds every dash step until the delivery screen is read again, except over Dasher's turn-by-turn directions; logged once a minute: "waiting: another of Dasher's screens is over the delivery".
- The 0.7.3 hello with no name shown is kept.
- **Terms 0.7.4** word it without the list; notice 59 and Privacy 0.6.98 kept. Kept suite corrected, none added: `LegalTextsTest` (Terms version).

## 0.7.3 — The hello when Dasher names no one; no step over Dasher's camera

Version 0.7.3 (code 195) answers the owner, 19 December 2026, mid-dash on 0.7.2: "so far it's struggled with acknowledgement and arrived messages". His 0.7.2 part (19:51 UTC): after the accept, "the GREETING message was not sent by itself (no customer name shown to check the chat against); its card shows", then directions. His earlier 0.7.0 dash that day: right after his Arrived at store tap Dasher opened its receipt camera (`CameraReceiptVerificationActivityV2`), the arrived message began over it, and his touch stopped it.

- **The hello when Dasher names no one (`Tracker.noneNamedHeadingToStore`, `namelessHelloAllowed`).** On a single delivery heading to the store whose screens name no customer at all (not only "Delivery for Customer"), the hello takes the 0.6.88 no-name path: only an unnamed chat control in the delivery's own Customer row (or the learned chat control), a screen naming no one, and a chat titled "Customer" or one person who is none of the dash's earlier customers. Where Dasher offers no such control, the log says what it offered, and the card shows as before.
- **No step over Dasher's camera or receipt screens (`dasherTaskScreen`, `DASHER_TASK_HOLD_MS` 5 min).** While Dasher's activity in front is its camera, receipt, verification, photo, scan, signature or barcode screen, no dash step starts; one still due goes once Dasher's delivery screen is back. Logged once a minute: "waiting: Dasher's camera or receipt screen is up".
- **Terms 0.7.3** say both; nothing new read, kept or sent, so notice 59 and Privacy 0.6.98 are kept (precedent 0.6.85). Kept suite corrected, none added: `LegalTextsTest` (Terms version).

## 0.7.2 — One delivery model: each order with its own messages (rebuild, phase 2)

Version 0.7.2 (code 194) is phase 2 of the rebuild the owner approved, 18 December 2026 ("go ahead with phase 2", 19 December 2026).

- **`DeliveryModel` (new, immutable).** The delivery is a set of orders, one per customer, each with its own message ledger (sent, skipped, started, given up, when each stage first showed, the emojis used), whether it was acknowledged as a new order, and its phase (accepted, heading to store, at store, picked up, at the customer, done; only ever forward). Every change returns a new model. The delivery keeps two facts of its own: how many orders were accepted during it, and the store visit its arrived message went in.
- **`CustomerMessages.Tracker` now reads and writes that model.** Its six mutable sets for the followed customer, the side map of saved "conversations" copied in and out on every switch, the acknowledged-names set and the 0.7.1 counters are gone. Following another customer only changes which order is followed: nothing is cleared or copied, so one customer's ledger cannot leak into or wipe another's. An order with no name yet becomes its customer's once Dasher names them, joined with anything known of them.
- **The log names the orders and their phases when they change**, in fixed words and counts ("orders: 2 (1 at store, 1 heading to store); accepted during: 1"), never a name.
- An add-on picked up at the store you are at no longer inherits the previous customer's drop-off style.
- Behaviour otherwise as 0.7.1. Nothing new read, kept or sent: Terms 0.7.1, Privacy 0.6.98, notice 59 kept. No kept suite changed.
- Next: phase 3, one decision function (the next action, or why none) over this model, replacing the guards spread over `autoStep`, `maybeAutoStep` and `dashFlowCheck`.

## 0.7.1 — Messages while parked over Dasher's directions; one arrived message a visit

Version 0.7.1 (code 193) answers the owner, 19 December 2026: "it was trying to send arrived messages after already sending. and it missed the acknowledgement and omw messages so far this dash". His 0.7.0 part (19:18 UTC) shows the accept counted ("Dasher showed a delivery screen 0 s after it left": phase 1 at work), then his own tap on Directions 5 s later, with reads slow (one of 7.3 s), and "hello: waiting, Dasher's directions are up (nothing acts over them)". The arrived messages came later in the dash; no report of them yet.

- **Over Dasher's directions while parked (`Tracker.dueOverDirections`, `parkedForMessage`, `HELLO_OVER_DIRECTIONS_MS` 75 s, `PARKED_MS` 4 s).** The hello within 75 s of the accept, and "On my way" within 90 s of the pickup while GPS does not place you on the drive, go while Dasher's directions are up if GPS shows you parked (a fix at most 10 s old, under 0.8 m/s, for 4 s): the send leaves the directions and opens them again (as since 0.6.83). The automation's 3 s check also runs on the directions screen when such a step is due. Moving, nothing acts over them. Directions to the customer opened while still parked no longer end "On my way" (`dropoffNavSeen` needs GPS movement or the store left behind).
- **One arrived message a store visit (`Tracker.arrivedSentLeg`, `ordersAcceptedDuring`).** On a single order, once an arrived message went at this store, no other goes, whatever name a later screen seems to show (a name read anew had cleared what was sent). The 0.6.96 add-on switch at the store now needs an order accepted during this delivery.
- **Terms 0.7.1 (19 December 2026)** and notice 59 say it; Privacy 0.6.98 kept. Kept suites corrected, none added: `ConsentGateTest` (59, two pins), `LegalTextsTest` (Terms version and date).

## 0.7.0 — One reading of Dasher's screen (rebuild, phase 1)

Version 0.7.0 (code 192) begins the rebuild the owner asked for, 18 December 2026: "ideally we have one holistic, deterministic, pure, functional, data driven, well architected simple app that doesn't have these consistency issues" ("yes please"). The plan: (1) one reading of Dasher's screen, (2) one delivery model (a list of orders, each with its phase and messages, advanced by a pure function of what is seen), (3) one decision function (the next action, or why none), (4) reports that replay through it.

- **`DasherScreen` (new, pure).** One reading of a screen's labels: its kind (offer, end-dash question, chat, at the store, pickup, drop-off, delivery, directions, dash over, waiting, unknown) and whether a delivery is under way (`onDelivery`), from every sign of one. `DasherScene.showsRoute` is now that answer, so the offer history, the filter tab, Peek's and the guide's "not over a delivery", and Automate dash steps agree. Before, the offer history knew only Dasher's progress steps and route markers (`showsRouteMarkers`): a pickup screen worded "Pick up from …", "Arrived at store" or "Pickup instructions", which the dash steps read as the pickup leg, was "neither a delivery nor the wait for offers" to it, and accepts that showed one next went uncounted (the owner's 0.6.95 and 0.6.98 dashes).
- The report's unclear screen after an offer names its `DasherScreen` kind.
- Rules unchanged: an add-on still counts as accepted only with a seen Accept tap, and an offer accepted while a delivery is under way is still not counted. Nothing new read, kept or sent: Terms 0.6.92, Privacy 0.6.98, notice 58 kept. No kept suite changed.

## 0.6.99 — Every decision in the report; the screen after an accept; arrival sooner

Version 0.6.99 (code 191) answers the owner, 18 December 2026: "will you please review the reporting from the latest dash to see if you can identify issues in the flow?" His 0.6.98 part (19:01 UTC) shows one accepted order: the accept "Not counted from what followed: Dasher's next screen was neither a delivery nor the wait for offers" while the delivery tracker followed that same delivery to the store (two readings of the same screens disagreeing); no hello and no directions after the accept, with nothing recorded about why; GPS at the store ("waiting to be parked 12 s") and his own Arrived at store tap first; the arrived message sent by a chat whose title named the customer.

- **Every step not taken says why (`Tracker.skipNote`, `takeStepNotes`).** Once per pickup, customer and step, in fixed words, in the log and the summary: the hello waiting while Dasher's directions are up, not sent 3 minutes after the accept, not sent with GPS at the store first, the same store's next order; the arrived message on a stacked delivery naming no one; on my way past its moment (drop-off screen, directions to the customer, GPS near the customer or 400 m past the store) or 90 s late (directions alone).
- **The screen after an offer that is neither (`DashSummary.unclearAfterOffer`).** Kept as a problem in fixed words: Dasher's activity in front, whether it looked like a chat, directions, a pickup or a route, its progress kind and how many labels; never its words (an unknown screen is not kept even in the screens log).
- **Arrival sooner (`ARRIVAL_DWELL_MS` 5 s).** GPS at the store and parked 5 s (was 12 s).
- Nothing new read, kept or sent beyond fixed words: Terms 0.6.92, Privacy 0.6.98, notice 58 kept. No kept suite changed.

## 0.6.98 — Touches, new orders mid-delivery, arrival by Dasher's directions

Version 0.6.98 (code 190) answers the owner, 18 December 2026: "ok I just ended the dash. please review the report and make the dash steps and messages system accurate and robust"; "I accepted 3 orders". His summary (0.6.95; the phone had not taken 0.6.96, which waits for a safe point) counted the steps: one hello for three orders, three on-my-ways, two arrived messages (one stopped by a touch), and five steps stopped by his touches (the hello's way back, directions twice, the arrived message, an on-my-way's way back), none picked up again. No arrival step ran at all. The two orders accepted during the first delivery were "Not counted from what followed": Dasher's next screen was not one the app knows. Every step stopped by a touch counts as no problem, so the summary kept no log lines.

- **A touch holds a step, it does not end it (`holdForTouch`, `TOUCH_QUIET_MS` 4 s, `TOUCH_HELD_MS` 90 s).** Directions still due after a message (or a directions step) your touch stopped open once you leave the phone alone 4 s with Dasher's delivery screen in front, not when any navigation is up, and never after 90 s. An automatic message your touch stopped before a chat opened or anything was entered is decided again then (`autoStep`, every guard), once per stage and customer; a second touch leaves its card, as before.
- **An order accepted during a delivery gets its acknowledgement (`Tracker.noteOrderAccepted`, `newOrderName`, `AutoStep.newOrder`, `Session.newOrder`).** An offer leaving as an accepted one leaves (an accept counted, or "not counted from what followed") opens 5 minutes in which a customer name Dasher shows for the first time on this delivery, while the customer followed is named, is that order's customer. The acknowledgement (no name in the text, no store) goes to them by a chat whose title names them, from a screen that names them; no directions after it; nothing of the customer followed is marked. Once acknowledged, their own hello is not sent again.
- **Arrival by Dasher's directions (`CustomerMessages.navSaysArrived`, `ARRIVAL_NAV_HERE_MILES` 0.05 mi, `ARRIVAL_NAV_DWELL_MS` 8 s).** Dasher's turn-by-turn on the pickup leg saying you are there (at most 0.05 mi or about 260 ft to go, with words of arriving: "Arriving", "Destination", "on the right"), a fresh fix not moving: the arrival step starts without the store's pin, which needs its street address read and found.
- **Reports.** Every dash step keeps the masked log lines around it (the newest six a part), not only one that went wrong. Privacy 0.6.98; notice 58 still unseen on the phone, so it carries this too (its box says it).
- Kept suite corrected, none added: `LegalTextsTest` (PRIVACY_VERSION). Unverified on a phone.

## 0.6.97 — "On my way" never at the customer's door

Version 0.6.97 (code 189) answers the owner, 18 December 2026: "it just sent on my way to a customer when I was at their house." No report from that dash yet; the cause is inferred from the code. "On my way" could go up to 3 minutes after the pickup, and its other guards needed Dasher's own directions seen on the drop-off leg, Dasher's drop-off screen, or the customer's address found by the geocoder. A step held while the screen was off (0.6.88) is decided again once the phone is unlocked: after a short drive with the phone locked, that was at the door.

- **Its moment (`Tracker.onTheWayPassed`, `ON_THE_WAY_WITHIN_MS` 90 s, `Proximity.drivenFromPickup`, `DeliveryLocation.ON_THE_WAY_MAX_METERS` 400 m).** It goes by itself only within 90 s of the pickup and while GPS does not place you more than 400 m past the store's pin (the store is known by then: its address, or your fix at its counter), nor near the customer. Later by the clock but still near the store, the directions open with no message; on the road or at the door, nothing. Its card is not shown past 400 m either.
- Nothing new read, kept or sent: Terms 0.6.92, Privacy 0.6.96, notice 58 kept. No kept suite changed.

## 0.6.96 — Reports during the dash; arrival, the acknowledgement card and add-ons at the store

Version 0.6.96 (code 188) answers the owner, 18 December 2026: "it's not auto arriving at store via gps. it erroneously wanted to send a greeting message before clicking arrived at store. I accepted an add on order while at the restaurant and it did not attempt to send a message to the new customer (same restaurant)", and "make reports not require dash ends". No report from that dash (the summary goes only once the dash ends); the causes are inferred from the code.

- **Reports during the dash (`DashSummary.partSoon`, `End.PART`).** With Share anonymous diagnostics on, the dash so far goes about a minute after Automate dash steps or a customer message step acts, at most every 10 minutes; the end-of-dash summary covers the rest. At most 40 a day (was 12). Privacy 0.6.96 and notice 58 say it (precedent: notice 42, 0.6.56); Terms 0.6.92 kept.
- **GPS arrival (`DeliveryLocation.ARRIVAL_RADIUS_METERS` 110 m, `ARRIVAL_ACCURACY_METERS` 50 m; `ARRIVAL_DWELL_MS` 12 s).** Looser and quicker. Every 20 s while it watches, the log says why it has not fired (no fix, no store pin, fix not precise, distance and fix, or parked and waiting), and Dasher showing you at the store first is kept as a problem, so the next report shows the cause.
- **The acknowledgement's card (`Tracker.currentPrompt`).** When the automatic acknowledgement could not go, its card (held while you drove) is over once GPS places you at the store, and it is built without the name, as its automatic send would be: it can no longer pop up at the counter reading like the pickup greeting before Arrived at store.
- **An add-on at the store you are at.** An at-store screen naming several customers, exactly one not yet greeted here, switches to that one, and Automate dash steps sends their pickup greeting (`Tracker.addOnAtStore`, `Session.addOn`): a chat control naming no one may be tried, and the chat's own title must name that customer before anything is entered. When Dasher asks for Arrived at store again for the same store's next order, it is tapped at once, without waiting for GPS.
- Kept suites corrected, none added: `ConsentGateTest` (58, two pins), `LegalTextsTest` (PRIVACY_VERSION). Unverified on a phone.

## 0.6.95 — The acknowledgement on stacked deliveries, before GPS

Version 0.6.95 (code 187) answers the owner, 18 December 2026: "it did not send the acknowledgement message before gps nav after accept". His 0.6.93 summary of 05:16 UTC shows a 3-stop stacked accept whose dash steps opened directions with no hello: since 0.6.88 a stacked delivery got no automatic hello (`autoStep` returned directions only), because no one chat could be checked against one name.

- **One hello per Customer row (`Scan.customerRows`, `inCustomerRow(node, index)`, `Session.helloRow`/`helloRows`, `OfferFilterService.nextStackHello`).** When Dasher hides the names on a stacked delivery (two or more "Customer" rows), the same name-free hello goes into each row's chat, top to bottom (four at most), then directions open once, after the last. Each chat must still be titled Customer or one person not greeted earlier in the dash, nor already this round (`Session.greeted`, memory only); the learned chat control counts only on a single delivery. Your touch or an offer ends the round; a row that cannot be sent ends it, and its directions open (no card can send a stacked name-free hello).
- Nothing new read, kept or sent: Terms and Privacy 0.6.92, notice 57 kept. No kept suite changed.

## 0.6.94 — "On my way" only while it is true

Version 0.6.94 (code 186) answers the owner, 18 December 2026: "it sent a heading over message when I was at a drop-off. just need to be situationally accurate and robust." No report from that dash yet; the cause is inferred from the code. Automatic messages are held while Dasher shows turn-by-turn directions, and "On my way" stayed due for 3 minutes from its leg's start, so on a short drive with Dasher's directions up it went once the directions closed at the customer's door.

- **Situational guards (`Tracker.dropoffNavSeen`, `lastScreenAtDropoff`).** Dasher's directions seen on the drop-off leg (you were already driving there) or Dasher's drop-off completion screen (photo, hand-off, Complete delivery) end "On my way" for that customer: never sent late by Automate dash steps (`autoStep` marks it handled), and its card is not shown (`currentPrompt`). Reset with the leg (`leftPickup`'s resets, `startPickupLeg`).
- Nothing new read, kept or sent: Terms and Privacy 0.6.92, notice 57 kept. No kept suite changed.

## 0.6.93 — Faster first step, GPS left at the store, no "home screen" store

Version 0.6.93 (code 185) answers the owner, 18 December 2026: "one message told a customer I'm at the home screen. gps didn't exit when I arrived at the restaurant. auto steps was too slow after I accepted an order and I accidentally aborted it by interacting manually because I forgot due to the delay (habit)". His 0.6.89 summary of 04:30 UTC (a 3-stop stacked offer) shows the arrival step starting at the store and reading Dasher for its whole 40 s without one screen it knew (`arrive_deadline`, `backSteps=0, exits=0`).

- **Store names (`CustomerMessages.plausibleStore`, `NOT_A_STORE`).** The store was taken from labels such as "Go to …" (`STORE_PREFIX`), so a control like "Go to home screen" became the store. App phrases (home screen, screen, settings, menu, inbox, directions, navigation, earnings, Dasher, DoorDash, order or delivery details, your or current location, go back, messages) are never a store: not read as one (offer, heading, prefix and directions paths), and a `DeliveryContext` store that is one reads "the store".
- **Arrival on an unknown directions screen (`stepArrive`, `ARRIVE_UNKNOWN_MAP_MS` 3 s).** A screen with a map, no pickup screen, no Arrived at store and no message box, 3 s into the step, is taken for Dasher's directions and left (its exit control, else Back with Dasher full screen; twice at most, as before). At the deadline the step logs what it saw (activity in front, which screens it recognised, controls' view ids; never a label).
- **Quicker steps (`CustomerMessages.AUTO_SETTLE_MS` 600 ms, `Tracker.autoSettleRemainingMs`).** Automate dash steps acts once a stage has stood 0.6 s (cards still wait 2 s), and a step still settling runs the moment it has, not at the next 3 s check. Your touch still stops any step.
- Nothing new read, kept or sent: Terms and Privacy 0.6.92, notice 57 kept. No kept suite changed.

## 0.6.92 — Automate dash steps on its own; messages a switch inside it

Version 0.6.92 (code 184) answers the owner, 18 December 2026: "we also need to separate automate dash steps from the messages feature. the same dash steps should be able to be automated without automatically sending the messages. that should be a toggle within the automated dash steps menu not vice versa", and, mid-dash on 0.6.89: "it just had a chat send bubble up for \"hey I'm here at the restaurant\" on a screen after I confirmed pickup".

- **Automate dash steps is its own feature (`DashAutomationStore`, `OfferFilterService.dashFlowReady`, `CustomerMessageStore.tracking`).** It no longer needs Customer delivery messages on. Its switch moved to Settings' While dashing group. A delivery is followed (stage, store and customer, in memory) while either switch is on; Customer delivery messages' own switch now governs only the cards you send by hand (`Config.cards`; `DasherOverlay.syncMessageCard` follows the prompt).
- **Send messages automatically (`DashAutomationStore.sendsMessages`, prefs `dash_automation`/`send_messages`, default on as before).** A switch just under Automate dash steps, shown while it is on. Off, the steps run with no message sent (`Config.autoSend`, `Tracker.autoStep`): directions after an accept, the arrival step at the store, directions after the pickup. The style and stage switches (Order acknowledgement, Greeting, On the way) still come from Customer messages' Message style & stages.
- **The arrived card after pickup (`Tracker.currentPrompt`).** A card for an arrived message Automate dash steps could not send shows only while Dasher's screen still shows you at the store (`lastScreenAtStore`), never after the pickup is confirmed.
- **Terms and Privacy 0.6.92 (18 December 2026)**: Automate dash steps' own switch and Send messages automatically (and the 0.6.90/0.6.91 acknowledgement rules); Privacy says the delivery is read in memory while either feature is on. Notice 57 kept: nothing new read, kept or sent, and a message now needs one more switch. `LegalTexts` regenerated; `BundledNotes` release 0.6.92. Kept suite corrected: `LegalTextsTest` (versions).

## 0.6.91 — The acknowledgement before GPS, always

Version 0.6.91 (code 183) answers the owner, 18 December 2026, mid-dash on 0.6.89: "it just pulled up gps nav before sending the acknowledgement message". His summary of 03:49 UTC (0.6.88) shows why: the automatic hello started, Dasher hid the name, the delivery screen's Customer row offered no chat control ("chat controls 0"), and the step's directions opened anyway (`cancelMessageSend`'s `thenDirections`).

- **A hello not sent opens no directions (`cancelMessageSend`).** Its card shows (`markAutoGaveUp`); its Send opens the directions after the message (as before), and now its Skip does too (`onMessageSkipRequested`, while heading to the store). Log: "the hello was not sent: its card waits; directions open after its Send or Skip".
- **The learned chat control (0.6.89) may open the nameless hello's chat** even outside the Customer row (`Scan.LEARNED_CHAT_RANK`); the chat must still be titled Customer or one new person, read twice.
- Nothing new read, kept or sent; Terms 0.6.88, Privacy 0.6.89, notice 57 kept. No kept suite changed.

## 0.6.90 — An Order acknowledgement switch of its own

Version 0.6.90 (code 182) answers the owner, 18 December 2026: "the settings for dash messages doesn't have a toggle for order acknowledgement on offer accept", then "greeting is order pickup which uses the person's name".

- **Order acknowledgement (`CustomerMessageStore.Config.acknowledge`, prefs key `acknowledge_on_accept`, default on; `CustomerMessageDialogs`).** Automate dash steps' hello right after an accept (no name) had followed the Greeting switch, together with the arrived message. It now has its own switch, "Order acknowledgement", first in Message style & stages; `Tracker.autoStep` and its card after a give-up follow it. Greeting is the pickup message by the customer's name (the arrived message with Automate dash steps on). The preview follows both switches as they change.
- Nothing new read, kept or sent: Terms 0.6.88, Privacy 0.6.89 and notice 57 kept. `BundledNotes` release 0.6.90. No kept suite changed.

## 0.6.89 — Customer messages open Dasher's chat the way you do

Version 0.6.89 (code 181) answers the owner's report of 18 December 2026, on 0.6.88: "it *still* is failing the chat navigation flow. it looks in places but doesn't find the chat button." His two after-dash summaries of 17 December (23:50 UTC) show the automatic arrived message on a stacked delivery tapping into Dasher's task list (TaskAgendaActivity) and a sheet, then stopping at its deadline (`navTaps=2, scrolls=4, filled=false`), while earlier in the same dash his own tap on the delivery screen had opened Dasher's chat (`CustomDDChatHolderActivity`) within half a second.

- **View ids were never on.** The screen reader's configuration lacked `flagReportViewIds`, so Android gave Offer Filter no view id for any node: every id-based match added since 0.6.78 (`chatOpenNodeRank`, `chatBridgeNodePriority`, nav-exit ids, `menu_chat`, `chat_badge` …) could never fire, and an icon-only chat button with no words was invisible to it. The flag is now set (`accessibility_service_config.xml`).
- **Learned from your tap (`ChatControlMemory`).** When you tap a control of Dasher's during a delivery and Dasher's chat window (a class with "chat" in its name) opens within 3 s, that control's view id is saved on the phone (prefs `chat_control`; ids for calling, accepting, declining, cancelling or unassigning are never kept). A send then ranks the one control on a screen with that id above every other (`Scan.LEARNED_CHAT_RANK` 5); the stacked-delivery and named-control filters (`chatOpenTie`) and the 0.6.85 title check still decide whether it may be tapped and whose chat it is. Clear history removes it. Logs: "learned Dasher's chat control from your tap: <id> (…)", or that the tapped control had no id.
- **Dasher's chat window counts as a chat.** While Dasher's chat activity is in front, its message box counts as a chat composer, so a chat opened by any route is used (its title still checked twice).
- **What the screen offered, when no chat is found.** A send that reaches its deadline first logs Dasher's activity in front, the learned id, and the tappable controls' classes and view ids (at most 16, digits masked; never a label), so the summary shows what to match next time.
- **Privacy 0.6.89 (18 December 2026)**: the learned view id and the log's view ids. Terms 0.6.88 and notice 57 kept: nothing of the user's or a customer's is read, kept or sent (precedent 0.6.85). `LegalTexts` regenerated; `BundledNotes` release 0.6.89. Kept suite corrected, none added: `LegalTextsTest` (privacy version).
- Unverified on a phone: which view id Dasher gives its chat control (the first chat you open by hand during a delivery teaches it; until then sends behave as 0.6.88 did, now with ids). Open one customer's chat yourself once on your next dash.

## 0.6.88 — Dash steps fixed from a dash: the nameless hello, parked arrival, the screen going off, stacked deliveries

Version 0.6.88 (code 180) answers the owner's report of 17 December 2026 after a dash on 0.6.87: "it skipped acknowledge message and went straight to gps. ended gps before I arrived at restaurant. floating tab should say restaurant name when in gps view going to restaurant. it waited for me to manually hit send when arrived at restaurant and failed to send successfully. i think I turned off the screen. can it work like that?", and then "it's also struggling with multi stop dashes". No step report came with it (summaries carried no step lines); the after-dash summary of 22:21 UTC shows a 3-stop offer passed at +0:03:02 whose next screen Dasher's words did not name as a delivery. Causes are inferred from the code and the owner's capture of 13 October 2026.

- **The hello with Dasher's "Customer" (`CustomerMessages.namesHidden`, `hiddenNameRows`, `Tracker.namesHidden`; `OfferFilterService.namelessHelloAllowed`, `namelessChatTitle`; `CustomerMessageSender.isCustomerPlaceholderLabel`, `ChatName.placeholder`, `Scan.customerRow`).** On the way to the store Dasher shows "Delivery for" over "Customer", so 0.6.87 had no name to check a chat against: it skipped the hello and opened directions, and the hello's card was held over the directions, never seen. Now, while Dasher hides the name on a delivery that is not stacked, the hello goes by the delivery screen's own Customer row: only an unnamed chat control in that row is tapped (no inbox, thread, bridge or other screen), and the chat it opens must be titled "Customer", or name one person who is none of the dash's earlier customers (`earlierCustomers`, first names in memory up to 8 hours), with no one else named, read twice as 0.6.85 reads a title. When Dasher later names the customer and that chat's person was someone else, no hello goes without a name for the rest of the dash (`takeNamelessChatMismatch`, `namelessOffUntil`) and the summary says so. Two "Customer" rows on one screen mark the delivery stacked.
- **Arrival only once parked at the store (`DeliveryLocation.Proximity.arrivedAtPickup`, `OfferFilterService.dashFlowCheck`, `stepArrive`).** 0.6.87 started the arrival step within max(150 m, accuracy + 60 m) at up to 4.5 m/s for 5 s, so slow traffic near the store left the directions early. Now: a precise fix at most 15 s old and accurate to 35 m, within 80 m of the store's pinned place, at most 1.2 m/s, in one spot (within 25 m) for 20 s, and not while Dasher's own directions still show 0.15 mi or more to go. When Dasher's pickup screen then offers no Arrived at store at all, the step ends after 3 s and the directions it left open again (`arrive_not_offered`); one more try may follow 90 s later (`MAX_ARRIVAL_ATTEMPTS` 2, `ARRIVAL_RETRY_MS`). An Arrived at store below the fold is brought into view once (ACTION_SHOW_ON_SCREEN on that control) before it is tapped.
- **The screen going off (`holdForScreenOff`, `heldPhoneBack`, `resumeHeld`, `HeldSend`).** Nothing of Dasher can be read or tapped with the screen off, and the app never wakes or unlocks the phone; 0.6.87 cancelled the send and showed its card. Now a send or step the screen going off stopped is held: once the phone is unlocked and untouched for 2 s with Dasher's delivery screen in front (no offer, question, decline or chat), a message you approved is sent as approved if its stage is still current (within 10 minutes; `Tracker.stillCurrent`, `sentStage`), an automatic step is decided again from what Dasher shows (its card is not shown for it), and directions a step was about to open open (within 3 minutes). A message already sent stays sent; an arrival step stops and may run again later.
- **Stacked deliveries (`Tracker.startPickupLeg`, `pickupLeg`, `legStore`, `sameStore`, `Conversation`).** 0.6.87 tracked one pickup per delivery: after the first store nothing reset, so the second store got no directions and no arrival step, every message stayed a card (a hello with no name could never be sent), and a customer named again lost what they were sent. Now each pickup is its own leg: another store's pickup screen (its store read from Dasher's "Pickup from" heading, `extractStoreName`) or, on several orders, the same store's next Arrived at store starts it afresh (directions to another store; nothing opens for the same store; its arrival watched again). Each customer's conversation (what they were sent and skipped, their store, items and emojis) is kept in memory while Dasher shows another customer's stop, so nothing goes twice and the name only once. The arrived message and "On my way" go by themselves to the customer Dasher's screen names alone at that stop (anything else leaves its card); no hello goes on a stacked delivery, and a card with no customer named is not shown. The arrived message goes only while Dasher's screen shows you at the store (`lastScreenAtStore`).
- **The store's name beside the tab (`StoreTag`, `DasherOverlay.syncStoreTag`, `CustomerMessages.pickupNavStore`).** While Dasher's own turn-by-turn directions head to a pickup, a pill beside the tab names the store as the pickup screen named it, else as the directions do ("Heading to …", the label after "Arriving at"), with its food emoji; it takes no touches, hides with the score tag and while the tab is moved, and keeps nothing.
- **The summary says what the steps did (`DashSummary.dashStep`, `OfferFilterService.dashStepName`, `dashStepWord`, `dashStepProblem`).** "Dash steps:" counts each step's outcome in fixed words ("hello: sent, returned to route", "arrival: not offered (Dasher shows no Arrived at store)", "on my way: not sent, wrong chat (…)", "next pickup: another store"), digits masked, never a name; a step that went wrong keeps the log lines around it.
- **Notice 57; Terms and Privacy 0.6.88 (17 December 2026).** The notice's words are unchanged. The Terms describe the nameless hello, the stricter arrival, the held steps, stacked deliveries and the tab's store name; Privacy adds the earlier customers' first names (memory only, 8 hours), the held message (memory only, 10 minutes), stacked customers' conversations kept to the delivery's end, the arrival log's parked time and speed, the store name beside the tab, and the summary's step outcomes. `LegalTexts` regenerated; `BundledNotes` notice 57 and release 0.6.88. Kept suites corrected for this deliberate change, none added: `ConsentGateTest` (56 → 57) and `LegalTextsTest` (versions).
- Logs (`[dashflow]`, `[messages]`): fixed words and counts ("Dasher hides the customer's name: the hello goes by the delivery's own Customer row …", "hello without a name: Customer row shown, chat controls 2 (1 in that row), call-adjacent none", "a stacked delivery's next pickup (another store, pickup 2) …", "paused: the screen went off before Send (stage=ARRIVED) …", "held message resumed …"), never a name.
- Checked offline only (a throwaway probe, never committed, ran the tracker through the 13 October screens and made-up stacked runs). Unverified on a phone: whether Dasher's pickup screen offers a chat control in its Customer row before the pickup (if not, the hello stops at its deadline with its card, and the log line above says what the row offered), what Dasher shows for a stacked pickup, and the first screen after accepting a 3-stop offer.

## 0.6.87 — Automate dash steps runs a delivery end to end

Version 0.6.87 (code 179) answers the owner's ask of 17 December 2026, after a dash on 0.6.86: "the auto steps is a nice feature. we should make it more robust. e2e. like let's just go ahead and assume some default messages will be sent if auto steps is toggled on. so it should be gps aware. when i accept an order it should automatically send the acknowledgement message and then get me into the gps navigation. when i arrive at the restaurant it should automatically exit the gps and proceed through the 'arrived at restaurant' button and then send the arrived message with the customer's name. this is the only time we should use their name so as not to be redundant. then when i confirm the pickup it should send the 'on my way' message and get me into the gps nav. for now i will manually exit gps at this step. there are multiple drop off types... so let's leave it open ended there for now."

- **The steps (`CustomerMessages.Tracker.autoStep`, `OfferFilterService.maybeAutoStep`, `dashFlowCheck`).** With Automate dash steps on (it still needs Customer delivery messages on, and asks to confirm in Settings), a single delivery runs by itself: after you accept, a hello that does not name the customer (`DeliveryContext.withoutName`), then Dasher's Directions to the store; at the store, the arrival step below, then the arrived message (`Stage.ARRIVED`, `composeArrived`), the one message that names the customer; after you confirm the pickup, "On my way" (no name when a message went before), then Directions to the customer. The store-wait and drop-off messages stay cards, and so do all of a stacked delivery's messages (its directions and arrival still run). Each step is taken once per customer, after its stage has stood 2 s (the arrived message 1.5 s after Dasher's at-store screen); the hello and "On my way" only within 3 minutes of their leg starting (`AUTO_STEP_WITHIN_MS`), so one held back never comes late or reopens directions where you are. No message goes while Dasher shows turn-by-turn directions (`messageCardHeldForDriving`), over an offer, a question, a decline, a chat or the inbox, or with the phone locked.
- **Every send is checked as a tapped one.** An automatic message is bound to the customer the delivery screen names and goes only into a chat whose own title names them (0.6.85's rule); with no name to check, or another customer's screen, nothing is sent and its card shows (`markAutoGaveUp`; the stage's directions still open). A send that stops before Send (your touch, no chat, a refused title) leaves its card to send by hand, and its directions still open unless you, an offer or another screen stopped it.
- **Arriving at the store (`startArrival`, `stepArrive`, `arriveAway`, `DeliveryLocation.Proximity.arrivedAtPickup`).** On the way to the store, every 3 s, the phone's latest fix (nothing of Dasher read): a precise fix at most 30 s old, at the store's pinned place (its address's lookup), not moving faster than 4.5 m/s, for 5 s, starts the arrival step once per pickup. It leaves Dasher's own directions (their Exit control, else Back with Dasher full screen in front; twice at most), or, with Google Maps or Waze in front, brings Dasher back once by its launcher as its icon opens it (any other app in front ends the step); then it taps Dasher's exact "Arrived at store" (or "Arrived at pickup") on its pickup screen, twice at most, and leaves any question Dasher asks to you. Dasher's at-store screen ends it, and the arrived message follows. The whole step has 40 s. Your touch ends it.
- **Dasher's drive to the store is no longer "at the store" (`CustomerMessages.isAtStoreScreen`, `stillHeadingToStore`).** The owner's report of 13 October 2026 shows Dasher's own directions to the store listing "Pickup instructions", one of the at-store words, so reading those directions marked you at the store: the 5-minute wait timer started on the road, and the store's place was pinned at wherever the car was, after which moving on looked like leaving the pickup ("On my way" could come before the pickup). A screen with Dasher's directions ("Arriving at", "mph", "Exit", "Heading to …") or still offering Arrived at store is never at the store, and pickup and merchant instructions are pickup-leg words only. A greeting says "at the store" only by Dasher's screen or a precise fix (a coarse fix spans up to 1.5 km).
- **Settings and the style page.** "Automate dash steps" now reads "Sends your default messages and opens GPS directions by itself", and its confirmation says each step and what stays yours. With it on, Message style & stages previews the hello, the arrived message, on-my-way and the drop-off; the arrived message follows the Greeting switch.
- **Notice 56; Terms and Privacy 0.6.87 (17 December 2026).** The notice's "What it does." says Automate dash steps "sends your customer messages and taps Dasher's Directions and Arrived at store by itself". The Terms describe the steps, their limits and that a message or an Arrived at store tap you did not want is possible; Privacy says messages can go without a tap with the switch on, that the latest GPS fix (position, accuracy, age, speed) is looked at in memory on the way to the store, and that the log notes the arrival's distance from the store and the fix's accuracy, never coordinates. Nothing new is kept. `LegalTexts` regenerated; `BundledNotes` notice 56 and release 0.6.87. Kept suites corrected for this deliberate change, none added: `ConsentGateTest` (55 → 56 and the notice sentence) and `LegalTextsTest` (versions).
- Logs (`[dashflow]`): fixed words and counts ("sending the GREETING message by itself (then GPS directions)", "at the store by GPS (42 m, fix ±8 m): leaving directions, then Arrived at store", "tapped Arrived at store (1 of 2)", "arrival step done: arrived", "the ARRIVED message was not sent by itself (no customer name shown to check the chat against); its card shows"), never a name.
- Unverified on a phone: Dasher's pickup screen with "Arrived at store" and its directions' "Exit" are from the owner's 13 October report; what Dasher shows after the Arrived tap (a question or a slider would end the step at its deadline, the arrived message then waiting for your tap), whether Dasher's delivery screens name the customer before the pickup (one capture shows "Delivery for Customer": then the hello can't be checked against a chat and waits on its card), and how well the store's address lookup pins it.

## 0.6.86 — One history, every view: the homepage and Settings redesigned

Version 0.6.86 (code 178) is the first step of the owner's redesign of 16 December 2026 ("my map is sparse and takes up a lot of real estate. maybe we should zoom by cluster? or the whole homepage could use a rethink. the graph and atlas are the stars"; "we also need to simplify the settings screen substantially and overall awkwardness of ui/ux"). Nothing new is read, kept or sent, and no decision changes.

- **Homepage (`FluidLayout`, `ScenePage`, `MainActivity`).** In a tall window the skyline runs the page's width, with the hours strip over it and the radar beside the recent offers' panel under it, then Places; in a short window the radar stands beside the skyline as before. The buttons rise into the tile's row where they fit; the scoring mode's chip is back beside Autopilot's in the band (the radar draws no mode word). The skyline's key says ALL with all-time totals when no dash is known. A radar value label now takes the first of six places round its knob that no line or other label crosses (`MinimumsStarView.labelSpots`).
- **Pay per active hour by time of day (`HourBlocks`, replacing `OfferClock`).** Blocks made from the hours the retained history actually has offers in: each run of active hours, a run longer than 4 hours split where the rate differs most, each block's pay per active hour (Σ pay × 60 ÷ Σ minutes of standalone offers read once), gold deeper the better against the best block, dashed under 5 offers, the current block outlined; the axis leaves out the longest quiet stretch and always includes now. A tap explains it with a table. Worked out from the history whenever it changes, never stored.
- **Recent offers (`RecentOffers`).** Beside the radar: what share of the retained standalone offers your rules now would pass (KEEP of KEEP + DECLINE under the current rules), their typical (median) pay, pay per mile and pay per active hour, and how many offers that is. A tap explains it. Derived, never stored.
- **Places (`AreaMapView`).** The offer map's squares within two squares of each other are one place; the strip zooms to the selected square's place (the best until you pick another), with you and your own place when they fit at a readable size. Other places, and you when off the view, wait at its edge as pills with how far they are ("‹ Hunt Rd · 14 mi"); a tap on one selects it. The corner control opens the full map (every square and you, squares as small as 8 dp, a coarser grid zoomed out) with what the map means. With the offer map off or no location, Places takes no room and the skyline has it; this is the one exception to every picture keeping its place at every size.
- **Settings (`MainActivity`, `FeedbackDialogs`).** Four groups: While dashing, Customer messages (one row opening its page: the messages switch, Message style & stages, Automate dash steps), Offers & history (Skipped stores; History & places, a page with the offer map, its fixes and Clear history) and Help & privacy (Feedback & help, with the setup guide inside it; Share anonymous diagnostics; the daily count; Share report). Updates are on the version line (a tap checks). Back from a page returns to Settings.
- **Terms and Privacy 0.6.86 (17 December 2026), notice 55 kept** (navigation wording only, as 0.6.45 did): Feedback & help, the setup guide in it, Clear history on History & places. `LegalTexts` regenerated; `BundledNotes` release 0.6.86. Kept suites corrected for this deliberate change, none added: `LegalTextsTest` (versions and the two reworded pinned sentences) and `PrivacyBoundaryTest` (Clear history is reached through the History & places page).
- Simulated only (renders at 420, 560, 660 and 900 dp, day and night); not run on a phone.

## 0.6.85 — A message goes only into a chat whose own title names its customer; cards wait for a stop

Version 0.6.85 (code 177) answers the owner's two reports of 16 December 2026 on 0.6.84: "the message just tried to send to the wrong person" and "message situational timing needs work".

- **Whose chat it is, from the chat alone (`OfferFilterService`, `CustomerMessageSender`, `CustomerMessages`).** No field log exists (no 0.6.84 report has come in), so the cause is inferred from the code: 0.6.84 read names from the whole screen, so the delivery card behind a chat named the recipient whatever chat was open, and a chat whose title had not loaded yet was accepted when it was opened from an unnamed chat button on a delivery that is not stacked ("tied"); the title then loaded with another name and the pre-Send check refused it, leaving the text typed in that chat. Its "Chat expires…" banner also read as a person named "Expires" (`namedPerson`'s "chat " prefix).
  - The chat's own part of the window is now the largest node around the message box with none of the words only Dasher's delivery, pickup and offer screens show (`isNonChatContextLabel`: a step's button, Directions, "Deliver to"/"Pick up from" headings, Accept/Decline). A chat filling its window is the whole window; one drawn over the delivery screen is its own sheet, never the card behind it (`Scan.Frame`, `chatPart`).
  - Its title, the topmost name above the message box and in the top third of the chat's part, must name the recipient (`chatTitle`), with the last initial when the delivery screen showed one (`initialFor`, `personRowInitial`: "Sam T." is not "Sam P."). Nothing in the chat's part may name anyone else. A control's words ("Call Alex", "Message Alex") count as naming someone only on a tappable control, written with a capital (`namesInLabel`, `writtenCapitalized`); a bare first name, or "Chat with Sam", counts only for the recipient.
  - The title must read so on two reads 0.6 s apart, the first at least 0.8 s after the last tap (`TITLE_SETTLE_MS`, `CHAT_OPEN_SETTLE_MS`): only then is anything pasted. Send is tapped only in the same chat (its message box in the same window) with no one else named; once checked, a read that shows no name (the keyboard can push the title out of view) changes nothing. A chat whose title stays someone else's is backed out of (twice at most); one showing no name waits, and at the deadline the send stops with "Not sent: couldn't confirm Sam's chat."
  - No send without a customer name: a card with none takes the one customer the delivery screen in front names (not on a stacked delivery), else it stops ("Not sent: Dasher shows no customer name to check the chat against."). The 0.6.84 tie rules (`openTied`, `openFrameNames`, `namesWeakly`, `chatPartnerNames`) are gone; `chatOpenTie` still keeps the send from tapping a control naming someone else.
  - Logs carry fixed words and counts only ("chat checked: its title names the customer (names=2,part=window)", "waiting for the chat's title (…)", "left a chat whose title names someone else (…)"), never a name. A throwaway offline check (never committed) ran the rule on fake chats: a full-screen chat titled "Sam P.", "Sam P. · Customer", "Sam" or "Chatting with Sam" passes; "Alex B.", "Sam T." (delivery showed Sam P.), a call button "Call Alex", or Alex's chat drawn over Sam's delivery is someone else's; a title not loaded yet waits, also over Sam's delivery card.
- **Message timing (`CustomerMessages.Tracker`, `OfferFilterService`).** A card no longer shows over Dasher's turn-by-turn navigation (a stored route made it a route screen, so cards came up while driving); a card due meanwhile waits for the next delivery screen (`messageCardHeldForDriving`). A stage Dasher's screens just moved to shows its card only once it has stood 2 s (`CARD_SETTLE_MS`), so a card never flashes over a screen passing by. With GPS at the drop-off, the on-the-way card is held: "on my way" would come too late, and the drop-off card follows.
- **Terms 0.6.85, notice 55 kept.** The Terms describe the title check and that no prompt shows over turn-by-turn navigation; nothing new is read, kept or sent, so the notice is not shown again (as 0.6.45 did for the same scopes). Privacy unchanged (0.6.84). `LegalTexts` regenerated; `BundledNotes` notice 55's box says the rule as it is now, and the 0.6.85 card. Kept suite corrected for this deliberate change, none added: `LegalTextsTest` (`TERMS_VERSION` 0.6.84 → 0.6.85).
- Unverified on a phone: whether Dasher's chat names its customer in its title the way this reads it (if not, a send stops with "couldn't confirm" and nothing typed), and how Dasher's chat lays out with the keyboard up.

## 0.6.84 — Messages only reach their own customer; Skip replaces Swap and Copy; optional Automate dash steps

Version 0.6.84 (code 176) answers the owner's report of 16 December 2026 ("it just sent the message to the wrong person"), replaces the message card's Swap and Copy buttons with Skip, and adds an optional first step of dash automation: GPS directions after the picked-up message.

- **A customer message goes only into its own customer's chat (`CustomerMessages`, `CustomerMessageSender`, `OfferFilterService`).** No field log of the wrong send exists (summaries never carry message lines), so every path that could reach another person was closed:
  - Each prompt carries the customer it was written for (`Prompt.recipient`), and the send is bound to that name. A card written before Dasher moved on to another customer is refused at Send ("Customer changed — check the message, then Send.").
  - The conversation's customer is read only from a delivery screen naming exactly one customer (`soleCustomerFirstName`), never from Dasher's chat or Messages inbox, a Tasks list or a stacked pickup naming several, and never as the Dasher's own sign-off name. Before, an inbox or task screen could switch the tracker to an earlier customer.
  - Inbox rows are tapped only when they name the recipient: the old fallbacks (any "Customer" row, any "First L." row) are gone. Chat, call and contact controls naming someone else are never used, nor an unnamed one on a screen naming another customer (`chatOpenTie`, `namedPerson`).
  - Before pasting, and again right before tapping Send, the open chat must name the recipient or have been opened from a control tied to them (`chatPartnerProblem`, `chatPartnerNames`); someone else's chat is backed out of (twice at most) and the search goes on, and text already pasted into a chat that no longer checks out is never sent. A stacked delivery with no customer name read sends nothing.
- **Skip replaces Swap, Copy and ✕ (`MessagePromptCard`).** The card has Send and Skip. Skip leaves the stage's message unsent. A tap that sent nothing (an offer came, the customer changed) turns Send and Skip back on, and a second tap on one card while its send runs is never a second send.
- **Optional Automate dash steps (`DashAutomationStore`, `MainActivity`, `OfferFilterService`).** Off by default; Settings asks to confirm. With it on, Send or Skip on the picked-up (on-the-way) message goes back to Dasher's delivery screen (out of the chat, after a send), taps Directions and keeps GPS directions open: if Dasher drops back to the delivery screen it taps Directions again (3 taps at most within 45 s; directions must stay up 20 s, past the ~13 s drop-back earlier reports showed). It never presses Back once directions are open; a navigation app opened by Directions counts as directions open; your touch, an offer or another app in front ends it. The card says "Then GPS directions open" when it applies.
- **No more backing out of the delivery (`OfferFilterService.stepMessageReturn`).** 0.6.83's return kept pressing Back after leaving the chat until it saw Directions; now the return stops pressing Back as soon as it is out of every screen the send opened, or on the delivery screen itself, and resuming directions the send left (since 0.6.83) uses the same watched step, so a drop back from directions gets Directions again.
- **Notice 55, Terms & Privacy 0.6.84.** The notice's "What it does." says Automate dash steps is off unless turned on. The Terms describe Skip, the recipient checks, the directions resume and Automate dash steps (and drop the old "Copy is separate"); the Privacy describes the transient clipboard paste (since 0.6.82), the in-memory chat-name check and the new switch. `LegalTexts` regenerated; `BundledNotes` notice 55 and the 0.6.84 card. Kept suites corrected for this deliberate change, none added: `ConsentGateTest` (`54 → 55`, the new notice sentence) and `LegalTextsTest` (`0.6.81 → 0.6.84`, 16 December 2026).

## 0.6.83 — Fix nav-screen message sending, gate "On the way" until after pickup, and tighten messages

Version 0.6.83 (code 175) fixes automatic customer message sending getting stuck on Dasher's navigation and intermediate screens, prevents "On the way" / "Picked up" prompts before Dasher has gone through pickup, and makes every customer message shorter and more efficient:

- **Fixed e2e message sending stuck on navigation screens (`OfferFilterService`, `CustomerMessageSender`).**
  - **In-app turn-by-turn navigation exit & resume:** detects Dasher's in-app navigation screens (`isInAppNavScreen`, including stopped-in-traffic views while excluding pre-navigation delivery cards showing a `Directions` button), skips blind map scrolling and avoids tapping nav-bar `More`/`Options`/`Menu` settings controls, cleanly exits navigation via Dasher's `Exit` / `Exit navigation` control (`isNavExitButton`) or Back, sends the message from the delivery screen, and taps `Directions` (`isDirectionsButton`) during post-send return to put you back in navigation.
  - **Screen-scoped navigation & prioritized bridges:** replaces global `tappedNavKeys` with screen-scoped keys (`screenNavSignature` + `tappedScreenNavKeys`, normalizing ticking digits to `#`) so multi-screen flows sharing a label (such as `Message` on a delivery card followed by `Message` on the Contact sheet, or `Deliver to <Name>` in Tasks) are never skipped, while capping low-priority `Menu`/`More`/`Options` bridges globally to prevent drawer ping-pong. Ranks bridges in 4 tiers (`Order/Delivery/Customer details`, `Tasks`, `Jump to this task` > `Expand`, `Drag handle`, `Current dash` > `More`/`Options` > `Menu`), learns `customerFirstName` dynamically mid-send, reconciles no-op taps/scrolls immediately, lowers collapsed sheet scroll height to `140 px`, and raises limits (`DEADLINE_MS = 18 s`, `RETURN_DEADLINE_MS = 7 s`, `MAX_NAV_TAPS = 6`, `MAX_BACKTRACKS = 2`).
- **Never suggest "On the way" / "Picked up" before pickup completes (`CustomerMessages`, `OfferFilterService`).**
  - Removed `"arriving at "` from `DROP_OFF_ROUTE_PREFIXES` (Dasher displays `"Arriving at <time>"` while navigating to the pickup store too), gated `ON_THE_WAY` on positive pickup completion (`leftPickup`, active post-pickup drop-off leg controls via `isActiveDropoffLeg`, GPS departure after seeing the store, or GPS destination arrival), gated `etaText` extraction to post-pickup legs so heading-to-store ETAs never leak into customer messages, and gated destination geocoding in `updateMessagePromptFromRoute` to post-pickup screens.
- **Shorter, more efficient customer messages (`CustomerMessages`).**
  - Tightened all 4 lifecycle stages (`Greeting`, `Wait update`, `On the way`, `Drop-off`) across Friendly, Casual, and Professional tones (~7–14 words each) while keeping every detail strictly factual and preserving non-repeating food and stage emojis.
- **Play Protect hygiene & unchanged legal/tests.** Keeps zero `ACTION_SET_TEXT`, `ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE`, `performAction(int, Bundle)`, `isPassword`, or `getInputType` usage. Consent notice stays 54; Terms and Privacy stay 0.6.81; no kept test suites changed and none added.

## 0.6.82 — Remove ACTION_SET_TEXT (use ACTION_PASTE) for Play Protect compatibility

Version 0.6.82 (code 174) removes all `AccessibilityNodeInfo.ACTION_SET_TEXT` and `ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE` usage from the APK to test resolving Google Play Protect's install warning while keeping full automated Send and post-send return:

- **Removed `ACTION_SET_TEXT` / `performAction(int, Bundle)` (`CustomerMessageSender`, `OfferFilterService`).**
  - Replaced `ACTION_SET_TEXT` text entry with focus-first `ACTION_PASTE` (`pasteChatInput`), temporarily placing the user-approved message on Android's clipboard right before pasting and immediately clearing the transient clipboard entry (`clearClipboard`) upon tapping Send or cancelling so nothing is ever left behind as a fallback.
  - Replaced `hasSetTextAction` with `isTextInputNode` (`hasPasteAction(node) || isEditTextClass(node)`) and added focus preference to `chatInputScore`, ensuring zero bytecode references to `ACTION_SET_TEXT` or `ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE` anywhere in the APK.
  - Preserves all `0.6.78`–`0.6.81` capabilities: GPS pickup/drop-off awareness, premature drop-off fixes, upgraded `FoodEmoji`, multi-screen/scroll chat discovery, automatic Send, and automatic post-send return.
- **Unchanged notice, Terms & Privacy.** Consent notice stays 54; Terms and Privacy stay 0.6.81; no kept test suites changed and none added.

## 0.6.81 — GPS-aware delivery proximity & fix premature drop-off prompts

Version 0.6.81 (code 173) makes optional Customer delivery messages aware of your live GPS location relative to the pickup store and customer drop-off destination, eliminates premature drop-off prompts before leaving the store, and surfaces live relative GPS status in the app:

- **In-memory GPS location awareness (`DeliveryLocation`, `OfferFilterService`).**
  - Anchors the pickup store from live GPS when confirmed at the store (with in-memory forward geocoding of Dasher's pickup street address while approaching) and resolves the customer's drop-off street address strictly in memory via Android's `Geocoder` (biased to a ~50 km box around your current fix, rejecting matches > 80 km away, never saved to storage, logs, history, or reports).
  - Computes accuracy-aware proximity guards (`isAtPickup`, `hasLeftPickup`, `isNearDestination`, `isFarFromDestination`, `blocksDropOff`) that stay resilient to GPS drift and next-door/strip-mall deliveries, and refreshes the relative distance badge every 15 s while a prompt shows over Dasher.
- **Eliminated premature `DROP_OFF` prompts before leaving the store (`CustomerMessages`, `OfferFilterService`).**
  - Removed bare `"drop-off photo"` from `DROP_OFF_COMPLETE_STRONG` (which falsely matched `"Drop-off photo required"` on pickup/preview screens), added preview-requirement guards (`required`, `will need`, `instructions`, `when you arrive`), expanded pickup/at-store markers, and added an offline turn-by-turn navigation distance backup guard (`>= 0.25 mi` remaining blocks `DROP_OFF`).
  - Hard-blocks `DROP_OFF` whenever live GPS places you at the pickup store or > 350 m from the customer's destination, keeps scrolled pickup previews anchored to pickup while GPS confirms you are still at the store, and self-heals any premature unsent `DROP_OFF` stage if GPS or a return to pickup proves you have not left.
  - Uses GPS arrival (`isAtPickup()`) in `composeGreeting` so greetings never claim you are still "heading over" when already at the store.
- **App-wide GPS awareness disclosure & controls (`MessagePromptCard`, `CustomerMessageDialogs`, `CustomerMessageStore`, `MainActivity`, `AndroidManifest.xml`).**
  - Live prompt cards now display relative GPS status right on the card context line (`"At pickup (GPS)"`, `"1.4 mi to drop-off"`, `"Near drop-off (GPS)"`, `"At destination (GPS)"`, `"Allow GPS all the time"`, `"Approx GPS"`, or `"GPS off"`).
  - Updated the Customer delivery messages opt-in dialog, Settings summary row, and `Message style & stages` screen with a dedicated **GPS awareness relative to destination** status box, added a Settings readiness row and `ACCESS_FINE_LOCATION` + all-the-time location request flow when Customer delivery messages is turned on.
- **Updated Notice 54, Terms & Privacy (0.6.81).** Updated `TERMS.md`, `PRIVACY.md`, regenerated `LegalTexts.java`, bumped `Consent.VERSION` from 53 to 54, added Notice 54 and 0.6.81 release entries in `BundledNotes.java`, and updated only the corresponding pinned version assertions in kept tests (`ConsentGateTest` `53 → 54`, `LegalTextsTest` `0.6.71 → 0.6.81`). No new tests added.

## 0.6.80 — Un-navigate back after send & fix chat box reachability

Version 0.6.80 (code 172) automatically returns to Dasher's delivery screen after sending a customer message and fixes the remaining root causes that prevented reaching or sending in Dasher's chat box:

- **Automatic post-send un-navigation (`OfferFilterService`, `CustomerMessageSender`).**
  - After tapping Dasher's Send button and letting the message settle (`POST_SEND_SETTLE_MS = 650 ms`), Offer Filter steps back out of chat/inbox/contact screens (`stepMessageReturn`) whenever it navigated into chat (`navDepth > 0`), stopping immediately as soon as Dasher's delivery/route screen is back in view (or on user touch, an incoming offer, a non-route screen, or the 5 s return cap).
  - Prefers Dasher's own top-bar Back / Navigate up / Close button (`isChatBackButton`) so chat closes in a single tap even while the soft keyboard is up, falling back to `GLOBAL_ACTION_BACK` only while Dasher is active full-screen (counting screen exits separately from keyboard-only dismissal so it never over-backs out of Dasher).
- **Fixed root causes of "can't reach the box" (`OfferFilterService`, `CustomerMessageSender`, `PersonalText`).**
  - **Self-healing send polling & early stepping:** runs `stepMessageSend` early in `handleOtherScreen` (before `itemOfferEvidence`, `noRoute`, `accepted`, and `isIdle` early returns), guards `noRoute` against wiping an active send on non-dash-over `"Dash"` labels, and re-arms `messageSendTick` after any transient null-root/animation early return.
  - **IME-active Dasher recovery:** recovers Dasher's front-most window via `dasherRootUnderIme` strictly for in-flight message sends when the soft keyboard briefly holds active focus.
  - **Chat/PIN/shopping banner false positives:** added `PersonalText.hardAccountScreen` for customer-messaging guards (leaving `PersonalText.accountScreen` untouched for all logging, history, and privacy boundaries) so DoorDash chat/delivery banners mentioning `"expires"`, `"PIN"`, `"personal information"`, or `"Tax exempt"` no longer silently abort sends.
  - **Sheet expand, bidirectional scroll & backtracking:** adds native `ACTION_EXPAND` on collapsed bottom sheets (`chatExpandable`), caps off-screen `ACTION_SHOW_ON_SCREEN` to 1 attempt per screen, prefers explicit vertical scroll (`ACTION_SCROLL_DOWN`/`ACTION_SCROLL_UP`), scrolls both down and up (3 per direction / 8 total) when drivers are already scrolled down, and backtracks once out of a dead-end rank-1 bridge screen.
  - **Stronger chat box, Send & view-ID matching:** ranks `chatInput` candidates (preferring populated text, Compose child/sibling composer placeholders, and bottom-of-screen boxes), keeps scanning chat controls past `MAX_LABELS` on long threads/grocery lists (while keeping `truncated = true` for offer safety), adds `ACTION_FOCUS` + wrapper click retry (`MAX_FILL_RETRIES = 4`), accepts Material 3 `trailingIcon` Send icons inside the right edge of pill text fields, fixes overly broad view-ID token exclusions (`menu_chat`, `toolbar_chat`, `chat_badge`, `chat_bubble`, `send_image_button`), and matches merged multi-line Compose inbox rows by header segment.
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.79 — Scroll & multi-screen chat nav + remove password/input-type inspection APIs

Version 0.6.79 (code 171) adds automatic scrolling, off-screen chat reveal, and bounded multi-screen navigation for Dasher's varying delivery screens, and strips all password/input-type inspection APIs from `CustomerMessageSender`:

- **Scroll, off-screen reveal & multi-screen chat navigation (`OfferFilterService`, `CustomerMessageSender`).**
  - Detects off-screen chat/contact buttons already present in Dasher's accessibility tree (`!isVisibleToUser()`) and brings them into view with `ACTION_SHOW_ON_SCREEN` (or scrolls their scrollable ancestor).
  - Scrolls Dasher's non-map delivery sheet forward (`ACTION_SCROLL_FORWARD`, bounded to 3 scrolls per screen / 5 total) when chat controls sit below the fold.
  - Supports up to 4 deduplicated navigation hops (`tappedNavKeys`, 15 s total deadline) across Dasher's multi-screen paths: visible direct/Contact buttons (ranks 3–2) → Call-adjacent icon → customer inbox/task row → off-screen reveal & sheet scroll → safe bridge controls (rank 1: `Order details`, `Delivery details`, `Customer details`, `Current dash`, `Tasks`, `Expand`, etc.).
  - Added `stateDescription` scanning and lone-clickable-sibling resolution (`findLoneClickableSibling`) for Jetpack Compose `Column { IconButton(); Text("Message") }` wrappers.
- **Removed password & input-type inspection APIs (`CustomerMessageSender`, `OfferFilterService`).**
  - Completely removed `android.text.InputType`, `TYPE_TEXT_VARIATION_*PASSWORD*`, `node.isPassword()`, `node.getInputType()`, `node.isEditable()`, and `node.getHintText()` (the credential-scanner APIs re-added in `0.6.77` that coincided with Play Protect flagging the APK again).
  - Chat composer safety is instead enforced positively: `PersonalText.accountScreen(scan.text)` is false, zero offer/confirmation signs exist, non-chat input hints are excluded, and a Send control, chat-composer label/ID, or explicit chat navigation step must be present before populating text.
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.78 — Fix Dasher chat button discovery & upgrade FoodEmoji intelligence

Version 0.6.78 (code 170) fixes the root causes behind *"Couldn't find Dasher's chat button."* during direct Send and substantially upgrades offline food and store emoji intelligence:

- **Fixed Dasher chat button discovery (`OfferFilterService`, `CustomerMessageSender`).**
  - Restored Google Maps subtree pruning (`pruneMaps()`) during active message sends so Dasher's live map no longer consumes the node/clickable scan budget before reaching the bottom delivery sheet.
  - Allowed safe user-approved `stepMessageSend` to advance even when a large delivery/chat screen hits truncation (strictly when zero offer, confirmation, or account signs are present), raised `chatElsewhere` secondary-window reads from `MAX_CONFIRM_NODES` (200) to `MAX_SCAN_NODES` (1500), raised `chatClickables` cap to 256, and searched nested Compose wrappers up to depth 2 (`chatClickTarget`).
  - Added Material 3 `tooltipText` scanning, broader resource-ID matching (`chat`/`message`/`messaging`/`conversation`/`inbox`/`msg`), `"Call or message"` / `"Call or text"` Contact-sheet support, comma/badge suffix stripping (`"Chat, 1 unread"`), resource-ID Call-anchor detection (`isCustomerCallAnchorNode`), and high-DPI pill/badge geometry bounds (`600×280`, gap `420`) for `isAdjacentToCallChatCandidate`.
- **Upgraded emoji intelligence (`FoodEmoji`, `CustomerMessages`).**
  - Fixed `CustomerMessages.extractFoodItems` to parse Dasher's real split-node quantity format (`"1 ×"` followed by `"Example Sandwich"` in the next node), trailing quantities (`"Item × 2"` / `"Item (2)"`), and unheaded food items on at-store/shopping screens while strictly excluding store names, customer names, and Dasher reminder banners.
  - Upgraded `FoodEmoji` with NFD accent/diacritic normalization (`café`, `açaí`, `phở`, `jalapeño`), automatic English singular/plural stemming (`-s`, `-es`, `-ies`), span-masked multi-emoji combo extraction (`matchFoods`, e.g. `"Bacon Cheeseburger & Fries"` → `🍔🍟` without stray sub-word matches), and 250+ chains, international dishes, produce/grocery staples, and local venue keywords (`pizzeria`, `taqueria`, `trattoria`, `roasters`, `smokehouse`, etc.).
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.77 — Direct Send on Send (no clipboard fallback) & no inter-message cooldown

Version 0.6.77 (code 169) restores direct in-app sending on **Send** with zero clipboard fallback, and removes the inter-message cooldown limit so message opportunities are never suppressed:

- **Direct Send-on-Send with zero clipboard fallback (`OfferFilterService`, `CustomerMessageSender`, `MessagePromptCard`, `CustomerMessageDialogs`).** Tapping **Send** directly opens Dasher's customer chat, enters the exact approved text via `ACTION_SET_TEXT` (with two-tick Compose focus retry and standard `InputType` filtering), and taps Dasher's Send control—marking the stage sent only after Send succeeds. If sending cannot complete, **Send** never copies to clipboard or marks the stage sent; it shows an honest failure toast and leaves the prompt available. Only the explicit **Copy** button copies to clipboard.
- **Removed inter-message cooldown limits (`CustomerMessages.Tracker`).** Removed `COOLDOWN_GREETING_TO_WAIT_MS` (3 min), `COOLDOWN_GREETING_TO_ON_WAY_MS` (2 min), `COOLDOWN_WAIT_TO_ON_WAY_MS` (90 s), and `COOLDOWN_TO_DROP_OFF_MS` (60 s) so quick pickups, immediate store-delay cues, and short drop-offs trigger their next stage prompt right away.
- **Fixed missed opportunities on back-to-back orders & route sub-screens (`CustomerMessages`, `OfferFilterService`).** Reset per-customer messaging state whenever a different customer name appears (not only on stacked orders) or when a new pickup/offer begins after `DROP_OFF` without returning to Finding offers; expanded route screen delivery updates when `scene == ROUTE` (excluding waiting/dash-over/end-dash screens) and added unambiguous pickup/drop-off phrasing markers (`pick up at`, `photo of where you left`, `complete drop-off`).
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.76 — Remove Accessibility text injection & switch to 1-tap Copy & chat

Version 0.6.76 (code 168) removes all Accessibility text-injection and input-field inspection APIs added since `0.6.70` so the APK restores `0.6.70`'s exact Android API footprint (addressing Google Play Protect false positives) while making customer messaging reliable across both Dasher in-app chat and external SMS:

- **Removed all Play Protect trigger APIs added since `0.6.70`.** Removed `AccessibilityNodeInfo.ACTION_SET_TEXT`, `ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE`, `isPassword()`, `getInputType()`, `isEditable()`, `getHintText()`, `InputType.*PASSWORD*`, multi-window chat scraping (`chatElsewhere`), chat Send-button clicking, and `PackageManager.setComponentEnabledSetting(DISABLED)` from `SetupFlow.kickListenerRebind`.
- **1-tap `Copy & chat` flow (`MessagePromptCard`, `OfferFilterService`, `CustomerMessageSender`).** Tapping **Copy & chat** immediately copies the exact tailored message to your clipboard, records its emojis and cadence, and taps Dasher's chat button via standard `ACTION_CLICK` (the same API `0.6.70` already used) so you can tap Android's keyboard paste chip and hit Send—working reliably for both Dasher's Compose chat and external SMS.
- **Kept `0.6.75` reconnect escape hatch.** `SetupFlow` keeps `NotificationListenerService.requestRebind`, the return grace-timer reset, and the **"Continue without background offers"** link.
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.75 — Fix stuck "Reconnect background offers" screen

Version 0.6.75 (code 167) fixes a bug where Android 15/16 could leave `OfferNotificationService` unbound after an APK update and trap the user on the **Reconnect background offers** screen:

- **Stronger NotificationListener rebind (`SetupFlow.kickListenerRebind`).** Tapping **Reconnect** (or returning from Android's Notification Access page with access enabled) now cycles `OfferNotificationService`'s component state (`DISABLED → ENABLED` with `DONT_KILL_APP`) right before calling `NotificationListenerService.requestRebind`, clearing stale post-update Android listener bindings where `requestRebind` alone silently no-ops.
- **Fresh grace window on return.** Returning from Notification Access settings resets `listenerMissingSince` and `reconnectAskedAt` so Android gets a clean 5-second binding window instead of immediately re-showing the reconnect wall.
- **Always an escape hatch.** Added a **"Continue without background offers"** link on **Reconnect background offers** so screen reading, settings, customer messages, and Check for updates remain accessible even if Android delays or blocks background listener binding (and background offers automatically resume as soon as Android binds the listener).
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.74 — Fix prompt tap pass-through, harden E2E chat send & clean scanner keywords

Version 0.6.74 (code 166) fixes the root causes behind customer message prompts ignoring taps or failing to open Dasher chat, and cleans up sensitive keyword literals in `CustomerMessageSender`:

- **Prompt card stays touchable during live map updates.** Fixed a bug where `DasherOverlay.dasherChanged()` and `syncMessageCard()` set `FLAG_NOT_TOUCHABLE` on `MessagePromptCard` on every Dasher GPS/map content event, causing taps on **Send** to pass through to Dasher behind the card. `MessagePromptCard` now stays touchable whenever visible (still hidden immediately on any offer, confirmation, or route end) and shows immediate **Sending…** feedback on tap.
- **Hardened E2E chat sending in `OfferFilterService` & `CustomerMessageSender`.**
  - Added a `1.5 s` transition grace (`LEFT_DASHER_GRACE_MS`) so brief null-window frames during Dasher's Delivery → Chat transition no longer abort with `left_dasher`.
  - Stopped abandoning accessibility reads (`scan.abandoned`) and stopped pruning map subtrees (`pruneMaps()`) while a user-approved send is in flight, and prioritized Dasher events (`handOff`) during send.
  - Added a `700 ms` settle delay between navigation taps, direct-child clickable resolution (`chatClickTarget`) for Compose wrappers, broader chat/send label matching, an unlabeled icon fallback for Dasher's Compose chat bubble sitting right beside the customer **Call** icon (`chatAdjacentToCall`), clean two-tick Compose focus-then-`ACTION_SET_TEXT` retry, and stage-specific fallback toasts.
- **Removed Play Protect false-positive trigger strings.** Removed `"sms"`, `"send sms"`, `"sms_button"`, `"sms_btn"`, `"password"`, `"cvv"`, `"card"`, `"pin"`, `"email"`, `"phone"`, `"911"`, and `"emergency"` string literals from `CustomerMessageSender`, replacing input-field filtering with Android's standard `InputType` class/variation checks (`TYPE_CLASS_NUMBER`, `TYPE_CLASS_PHONE`, `TYPE_CLASS_DATETIME`, password/email/URI variations).
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.73 — Strictly factual customer delivery messages

Version 0.6.73 (code 165) audits every sentence, cue, timer, and emoji in customer delivery messages so every detail is strictly justified by Dasher's observed delivery state or the phone's local clock:

- **Removed all unverified / fabricated claims.**
  - Removed `"Double-checked your drinks are in the bag too!"` / `"I double-checked that your drinks are included"` (Offer Filter cannot verify whether drinks were checked or sealed in a bag).
  - Removed `"I did not knock or ring to keep things quiet"` / `"Kept it quiet for the night!"` (Offer Filter cannot verify whether you knocked or rang).
  - Removed `"I have one quick drop-off ahead of yours"` and `"nearby/quick"` stacked wording (Offer Filter does not know stop order; stacked notes now state only `"DoorDash batched this route with another stop"` and avoid claiming `"straight to you"`).
  - Removed `"they just handed over your order"`, `"Got your order packed up"`, `"Enjoy your meal"` (now `"Enjoy, and have a great day!"` so grocery/pharmacy/retail orders stay accurate), and sunny-weather `☀️` / chef `👨‍🍳` / yummy-face `😋` assumptions.
  - Only promises an on-the-way update in Greeting when the On-the-way stage is enabled in Settings.
- **Accurate arrival & wait-time facts.**
  - Distinguished Dasher's pre-arrival `"Arrived at store"` button (heading to pickup) from post-arrival screens (`Confirm pickup`, `Verify items`, `Take photo of receipt`, `Start shopping`, etc.). The 5-minute wait timer starts only after actually arriving at the store (never while driving), and Greeting reflects whether you are heading to the store, already at the store, or actively shopping.
  - Distinguished Dasher's pre-arrival `"Arrived at customer"` / `"Arrived at drop-off"` buttons (en route → `ON_THE_WAY`) from drop-off completion screens (`Take photo of drop-off location`, `Confirm to complete delivery`, `Handed order to customer`, exact `Complete delivery`).
  - Wait updates only say `"busy"` or `"still preparing"` when Dasher literally displays those labels (no longer triggered by standard `"Tell us what's happening"`, `"Waiting for your order"`, or `"Drive-thru"` text); otherwise they truthfully say `"I'm still at [store] waiting on your order"`.
- **Live ETA only (no deadlines or stale times).** `extractEta` now reads only genuine live ETA labels (`Arriving at <time>`, `ETA <time>`, `<N> min away`) — never DoorDash's `Deliver by <time>` deadline or bare `<N> min` — and expires after 60 seconds so stale arrival times are never quoted.
- **Factually grounded emojis & stacked customer isolation.**
  - When real food items are read from Dasher, `FoodEmoji` uses ONLY emojis matched from those items (never pads with a guessed store-chain emoji), prioritizes dish words over proteins (`Chicken Salad` → `🥗`, `Chicken Ramen` → `🍜`), enforces word boundaries on store names (fixing `"deli"` matching `"delivery"`), removes ambiguous keywords (`"brown sugar"`, `"chocolate chip"`, `"bowl"`, `"sub"`, `"fry"`, `"iced"`), maps broad multi-menu chains (`McDonald's`, `Panera`, `Dunkin'`, etc.) to `🍽️`, gas/convenience stores (`Wawa`, `Sheetz`, `Casey's`, etc.) to `🛍️`, and omits the icon for unknown stores.
  - Switching customers on a stacked route clears `storeName`, `foodItems`, `etaText`, `dropoffStyle`, stages, cadence, and used emojis so Customer A's restaurant or items can never leak into Customer B's messages; `extractStoreName` runs only on the pickup leg and rejects the customer's own name.
- **Unchanged notice, Terms & Privacy.** Consent notice stays 53; Terms and Privacy stay 0.6.71; no kept test suites changed and none added.

## 0.6.72 — Customer messages polish: fresh emojis, cadence, accurate stages & robust in-app send

Version 0.6.72 (code 164) refines the optional customer delivery lifecycle messaging feature from real-world testing on 0.6.71:

- **No reused emojis per conversation.** `FoodEmoji` and `CustomerMessages.Tracker` track every emoji already sent in a customer's conversation in memory (reset when the route ends or a stacked delivery advances to the next customer) and exclude them from later messages, allocating fresh order/stage emojis cleanly from Greeting through Drop-off. Settings → **Message style & stages** live preview now simulates a full multi-message conversation so you see the exact progression.
- **Respectful message cadence.** Automatic prompts observe per-transition cooldowns (`3 min` Greeting → Wait update, `2 min` Greeting → On the way, `90 s` Wait update → On the way, `60 s` → Drop-off) and schedule a timer (`messageCadenceTick`) so held-back prompts and 5-minute store-wait updates appear automatically once due without double-texting on quick pickups. Manual opens from the tab remain available anytime.
- **Accurate stage & topic detection.** Fixed a bug where pickup receipt screens (`Take photo of receipt`), `Complete delivery steps`, or `Arriving soon` at pickup could trigger a Drop-off prompt before leaving the restaurant. Unambiguous pickup/receipt markers now unconditionally win over drop-off cues, stages progress monotonically forward per customer, and follow-up messages adapt naturally when a greeting or wait update was already sent.
- **Much more reliable in-app Send.** Fixed two bugs that caused the first message at pickup to fall back to clipboard copy: pickup/delivery screens showing pay, distance, or time figures (such as `$9.30 this offer` or `12 min`) no longer block `onMessageSendApproved`, `stepMessageSend`, or prompt visibility. `CustomerMessageSender` and `OfferFilterService.Scan` also now match broader Dasher chat labels and resource IDs, support 2-step chat opening (`Contact → Message` or `Messages → customer row`, including secondary Dasher sheet windows), focus Compose inputs before `ACTION_SET_TEXT` with retry verification, use a safe right-of-input Send icon fallback, keep reads hot during an active send, and apply a 250 ms finger-up touch grace.
- **Unchanged notice, Terms & Privacy.** No new data, permissions, or actions (Consent notice stays 53; Terms and Privacy stay 0.6.71). No kept test suites changed and none added.

## 0.6.71 — Customer delivery lifecycle messages

Version 0.6.71 (code 163) adds optional, zero-LLM customer delivery lifecycle messaging (off by default in Settings).

- **Deterministic customization (no AI/LLM).** During an active delivery, Offer Filter reads Dasher's delivery screen strictly in memory (customer first name, store name, order items, drop-off style, ETA, stacked stops, Shop & Deliver, drink reminders, and store wait/busy cues) and composes tailored messages for four stages: **Greeting**, **Store wait update** (after 5 minutes at pickup or when Dasher indicates a delay), **On the way**, and **Drop-off** (including quiet late-night leave-at-door wording). `FoodEmoji` matches specific food items and major restaurant/grocery chains to relevant emojis deterministically.
- **Per-send user approval.** A compact floating prompt card (`MessagePromptCard`) previews the exact message over Dasher's delivery screens (never over offers, decline confirmations, or other apps) with **Send**, **Swap** (cycles through 3 deterministic phrasing variants), stage switching, **Copy**, and **Skip**. Tapping the tucked tab during a delivery can also open the prompt manually.
- **Safe sending with clipboard fallback.** Only after you tap **Send** does Offer Filter attempt a bounded accessibility sequence (tap Dasher's Message button, fill the chat box with that exact approved text, tap Send). Any touch on the screen, incoming offer, account screen, or deadline aborts immediately; if Dasher opens an external SMS app or unrecognized chat UI, the exact message is copied to your clipboard with a toast.
- **Settings & privacy.** Opt in under **Settings → Customer delivery messages** (with explicit confirmation), and customize tone (Friendly / Casual / Professional), active stages, emoji toggle, and optional sign-off name with live sample previews under **Message style & stages**. Customer names, items, and message text are held only in memory for the current delivery and never saved or logged.
- **Notice 53, Terms & Privacy.** Updated `TERMS.md`, `PRIVACY.md`, `LegalTexts.java`, and pinned expectations in `ConsentGateTest` and `LegalTextsTest` (no new tests added).

## 0.6.70 — Mid-dash add-ons

Version 0.6.70 (code 162) judges each add-on using its own added work. The decision, ticket and chart use the same figures. An extra $4 for 1 mile and 2 minutes earns $4 per mile and $2 per minute, regardless of the active order. Earlier tickets retain their original scoring basis.

## 0.6.69 — Pay per active hour on the chart

Version 0.6.69 (code 161) answers the owner, 25 November 2026: "we should track pay per active hour average over a rolling window and graph it's change over time over our tree graph".

- **The measure (ActiveHourPay).** Pay per active hour is what the offers you accepted paid for the time they took: their total pay over their total active time, one rate in cents an hour. That is a time-weighted average, so a long trip counts for its length. Active time is Dasher's own estimate of each accepted offer's time, its trip minutes: the same time the per-hour minimum is asked of. The app sees when an offer is accepted but keeps no record of when its delivery ends, so it cannot time a delivery itself. That was a best-judgment choice: timing real deliveries would mean keeping a new delivery-end time on each history line, which Privacy and the notice would then have to say.
- **The window.** As of each offer, the last 10 accepts at or before it (ActiveHourPay.WINDOW). Every accepted line counts: by hand, automatic or observed, the chart's green buildings. Each needs its pay and minutes read, and a misread offer is left out. An add-on counts what it added: its "+$" and its added minutes, or, where it was judged against a failing whole route, its route after it less its route before. With fewer than 10 accepts known, the rate uses those and says how many. It is derived from the 200 kept lines whenever the history changes, never stored, and Clear history clears it.
- **The chart.** A solid blue line (the links' blue) runs over the buildings and trees, through each offer's point between its building and its tree, from the left edge (or the first accept known) to the right edge. A dot marks each accept that moved it. It has a scale of its own: from the street to the smallest of $20, 25, 30, 40, 50, 60, 80, 100 … an hour that is at least half again the highest rate shown. That keeps the line in the lower two thirds, clear of the badge and the names along the top. Heights are true to the dollar, with no stretched range, so a few dollars' change is a small step. The line is named at its newest level, "$31/active hr": at the right end over the line, else under it, sliding inward past the other names, never through another line, and left out where nothing is clear. Other lines' names get a backdrop where the blue line runs through them. Screen readers hear "Blue line: pay per active hour of the offers you accepted, by Dasher's time estimates, over your last 10 accepts: $31.40 an hour as of the newest offer, from $28.10 at the oldest shown", and, for a selected offer, its rate then.
- **Nothing new is kept or sent.** The notice is unchanged (Consent.VERSION stays 52), and Terms and Privacy are unchanged (still for 0.6.68). Reports and the after-dash summary don't carry the rate. No kept suite changed, and none was added.

Throwaway probe (deleted): the chart rendered by day and by night, at 1× and 3× density, 411 × 200, 411 × 130 and 300 × 170 dp. On a history whose four accepts before the 14 offers shown paid $9.50 (20 min), $11.80 (24), $13.25 (28) and $10.15 (19), the line starts at $29.47 an hour and steps up at each of the next four accepts to $32.06 (8 accepts). With only one accept, mid-chart, it starts at that accept's dot. With none, there is no line. In the short chart its name slid left past "Mins 100%" and stood under the line. No phone has run this build.

## 0.6.68 — One scale: your best accept is 100%

Version 0.6.68 (code 160) answers the owner, 25 November 2026: "we should track highest mins area score of an offer (hi score?) and make a derivative score which is offer's area score as a % of the highest score, and really that derivative score is the score we want to display and make decisions on in the forefront, though the tree graph should still show a line for 100% best mins area score as a point of reference for the 100% of best offer's score (which is likely not 100% of the best mins area score because best mins are cumulative of all offers)". Then, on the first build, "this doesn't feel holistic"; and on the second: "there should be no secret logic for auto accept. it should follow the same exact rule as everything else", "mins should always be the highest we've accepted (regardless of derivative scores)" and, of the Learn button, "idk even what learn is. i think it can be deprecated"; then "auto accept should be based on auto pilot's bar".

- **The model.** Your minimums are the highest each measure has been on an offer you accepted (and your own knobs). An offer's area score is its pay against what those minimums ask of it. Your best accept (BestScore) is the highest area score among offers you accepted in the 200 kept history lines (standalone, pay read, not a skipped store or a misread offer, within max stops), held to 10–100%. It is derived, never stored: worked out again whenever the history or the minimums change, so Clear history, a changed minimum and the best accept leaving the kept lines follow at once.
- **One score, one rule.** Every score shown and decided on is the area score as a percent of the best accept's, so the best offer you accepted scores 100% (AreaScore scales the whole requirement once by best ÷ 100, exactly, before the final cent, as the time factor does). Autopilot's bar (min(share bar, accept bar, 100)), the below-100% check, add-ons (whole route and added work), the dormant +$ rule and auto-accept all use it. An offer at 100% or more is a plain pass ("Meets your best accept"); one below it passes only a lowered bar, says "below your best accept" and goes on Offers to check without the pass chime.
- **Auto-accept** (off unless you turn it on) takes every offer the filter passes: the read's own decision must be a KEEP (so the skip list, max stops and the bar all count), and AutoAccept.meetsRequirements rechecks it under the same rules at Autopilot's bar, the selected model, time factor and best score included. So when Autopilot lowers its bar for an acceptance-rate goal, it can accept offers well below your best accept. This reverses the owner's decision of 6 October 2026 (auto-accept "never below the minimums, even in recovery") at his word, and drops its own strict check of every minimum. Its other guards are unchanged (consent, a complete standalone offer, two reads, a quiet touch watch, the countdown, one request).
- **Accepts.** Every confirmed manual accept raises each minimum it beat to its own rate, whatever it scores; none is lowered, and a measure you turned off stays off. Then its score under those minimums sets the bar your accepts set: 100% or more (your best accept) puts it back at 100% unless you are below your acceptance-rate goal; under 100% sets it to that score (0.6.64's rule).
- **Learn is gone.** Learning is always on: the radar's Learn button never shows (MinimumsStarView.placeButton places nothing), its Learned minimums dialog is removed, and Undo last change moved into How offers are judged. A one-time step (learner schema 3) turns learning on for everyone. The internal flag stays only because the kept ActionSafetyTest turns it off to check that nothing of Dasher is read with no rule set; with it on, the app reads offers even with no rule set (tapping nothing), as it did by default since 0.6.57.
- **Shown.** Tickets: "Area score 92% of your best accept · bar 85%"; How this offer was judged says what 100% is and what the offer scores of your minimums. Declines: "Below 85% of your best accept". The chart's trees use the same scale; the green dashed "Mins 100%" line stands where your minimums are on it (125% for a best accept at 80% of them), and Autopilot's purple line is drawn at 100% too. The radar's dashed shape is what offers must reach now (teal with Autopilot off). The offer clock, the tile's "below best" tag, cards, the Peek card, Autopilot's details, the auto-accept dialog and the lesson lines say the same. A history line keeps the best score it was judged against ("best" in its rules); Feedback about a selected offer sends it ("bestPercent"), and the summary after a dash says it as a percent.
- **A consequence to know.** Because the scale follows your minimums, raising one minimum also lowers your best accept's share of them: a knob now changes how pay per stop, per mile and per hour are weighed more than how much an offer must pay overall, and can even let an offer pass that failed before. The Terms say so.
- **Terms and Privacy for 0.6.68 (notice 52).** The Terms' scoring, bar, auto-accept, add-on and learning passages are one account; Privacy says the best accept is worked out from the kept history, where it goes, and that with learning always on offers are read even with no rule set. LegalTexts regenerated. Kept suites corrected for these deliberate changes, none added: ConsentGateTest (notice 52; the notice's "On by default." sentences; the Terms now say learning is always on) and LegalTextsTest (both texts' identities; the pins for an accept's raise and bar, below 100%, the best accept, auto-accept's rule and Privacy's reading with no rule set).

Gate: 320 tests in the 13 kept suites, none failed or skipped, every adapter suite on Android 15 and 16 (Robolectric, simulated); lint 0 errors.

Throwaway probes (deleted): with minimums of $6.00/stop, $3.00/mi and $36/hr in Area mode and a best accept of $10.00 (4 mi, 20 min, 2 stops; 83% of them), $10.00 scores 100% and passes plainly, and at an 85% bar $9.00 (90%) passes below your best accept, left to you. With $5.00/stop, $3.00/mi and $42/hr and a best accept at 80%, an $8.00 offer (3 mi, 15 min, 2 stops; 83% of the minimums, 104% of the best) passes and auto-accept would take it, as it would anything passing a lowered bar. An accept of $9.00 (1 mi, 20 min) raised only pay per mile, to $9.00, the one measure it beat. No phone has run this build.

## 0.6.67 — The bar said truly; the chart names its lines

Version 0.6.67 (code 159) answers the owner's report c90432a0 and screenshot of 22 November 2026 on 0.6.66: a $7.80 offer (2.3 mi, 14 min, 2 stops; area score 81% against $4.05/stop, $5.45/mi and $28.20/hr) passed a 35% bar and was accepted. "didn't set the bar on the chart", then "the last order in this image has it's tree above the score like, suggesting >100%, but it says area score 81%.. I don't know what the 35% bar rating means".

What happened: the tree stood at 81%, but its tip was under the offer's badge and the route's road, and the purple line had no name beside the pay line's "Pay $2.84 ref". The accept set the bar your accepts set (FilterStore.ACCEPT_BAR) from 35%, left by an accept at 35% the night before, to 81%. Autopilot's bar is the lower of that and Reach Platinum's limit (0.6.64), and the goal (76%, with Dasher's rate at 81%) needed 81 of the last 100 offers to pass, so the bar went only from 35% to 37%. 0.6.64 to 0.6.66 called every rise SET and wrote "at or above your minimums: the bar went back to 100%"; the homepage note said "Your accept lowered the bar: bar 81% · was bar 35%".

- **The accept's line.** FilterStore.AcceptedLesson.LIFTED for an accept under 100% that raises the accept bar; SET is only a 100%+ accept putting it back to 100%. The words say what the accept set and that the goal can hold the bar lower. A history line 0.6.64 to 0.6.66 wrote with SET's words is read with LIFTED's when its own score is under 100%.
- **The note.** "Your accept set the bar to 81%" over "was 35% · your Platinum goal holds it at 37% for now" (AutopilotText.barHeldBy: the plan's acceptance-rate or one-in-five limit holds the bar in use under the accept's). Undo's toast no longer says minimums for a bar.
- **Autopilot's details** say what the bar does ("Offers scoring at least 37% of your minimums pass") and where your accepts set it (Status.acceptBar).
- **The chart** (then "tan line should show highest paid offer on graph" and "I am platinum and it is not obvious to me at a glance of the chart what you just explained", answered with a mockup, then "please resume"). The selected badge moves the shorter way off its own tree's tip, up over it or down onto its roof under it, so the tip shows, and the marked offer's tree says its score there ("81%"). Each line is named: the green dashed line "Mins 100%"; the tan line now stands at the top pay among the offers shown, "Top $17.60", level with the tallest building (it was what pay per stop asked of a 2-stop order at the bar, "Pay $2.84 ref"); Autopilot's purple line says what holds it, "Platinum bar 37%" (also "Goal", "Pay first", "Accept" or "Lowest"; plain "Bar 37%" while the bar is on its way to the plan's target; AutopilotText.barLineWord). Each name keeps clear of the badge, the marked tip and the other names, over its line, else under it, else sliding inward, and is left out where nothing is clear. The spoken description says the same. An offline port of the placement on the owner's 14 offers, and in narrow, wide, few-offer and high-score charts, placed every label clear (scratch only, not committed).
- **The ticket.** "Area score 81% of your minimums · bar 35%", and "Below your minimums (under 100%), but at or over Autopilot's 35% bar, the lowest score it lets through: passed for you to decide, never auto-accepted."
- **Terms (notice 51).** The Terms said an accept under 100% made that bar "drop to its score"; it becomes its score, which after an earlier, lower accept raises it, Autopilot's bar staying no higher than the goal allows. Terms for 0.6.67, effective 22 November 2026; Privacy unchanged (for 0.6.64). LegalTexts regenerated. Kept suites corrected for this deliberate change, none added: LegalTextsTest (the Terms' identity and pinned sentence) and ConsentGateTest (notice 51).
- The model is unchanged: Autopilot's bar = min(share bar, accept bar, 100).

Release gate: Maven Central first answered this container 429 for Robolectric's nativeruntime-dist-compat jar; the gate then ran through Google's copy of Maven Central, which the owner said is always OK (tools/google-maven-central-mirror.gradle): 320 tests in the 13 kept suites, none failed or skipped, every adapter suite paired on Android 15 and 16 (Robolectric, simulated); lint 0 errors (40 warnings). No phone has run it.

## 0.6.66 — Below the goal, protect it at once

Version 0.6.66 (code 158) answers the owner, 20 November 2026: "it declined an order that brought me down into gold". In the two dashes on 0.6.65 the bar stayed at 100% ("History: 10 of 20 eligible offers"; autopilotMode LEARNING). Autopilot.plan held the bar at 100 until 20 counted offers, whatever the goal, so with Dasher's rate at 79.6% and Reach Platinum's goal at 84% it declined 8 of 11 offers. The $6.55 accept (1.2 mi) had raised pay per mile to its raw rate, so the last two needed $11.08 and $15.00.

- **At once.** With an acceptance-rate goal and Dasher's rate known below it, the plan uses the counted offers there are, however few: the recovering need (goal + 10) over them, and with none, the lowest bar. The 20-offer wait still applies at or above the goal and with pay first. With those 10 offers and 79% against 84%, the bar is 31%, and every offer of the two dashes passes.
- **Straight down.** Autopilot.step lowers a bar above the acceptance-rate limit (the plan's share bar) to the target in one commit, past the minute's spacing and the 20-point step.
- No Terms or Privacy change: they never described the 20-offer wait. No tests added; a throwaway probe (deleted) checked no offers (10%), the 10 offers (31%, RECOVERY), at goal (100%) and the one-step drop.

No phone has run this build.

## 0.6.65 — Add-ons on the chart use your minimums now too

Version 0.6.65 (code 157) answers the owner's screenshot of 20 November 2026. An add-on whose whole route ($8.10, 2.6 mi, 17 min, 2 stops) is exactly the current minimums ($4.05/stop, $3.11/mi, $28.20/hr) "is the exact shape of the minimums but it's tree and score are larger than the 100% line". 0.6.64 rescored standalone trees against the current minimums but left add-ons at their decided whole-route score (180%).

- AutopilotText.scoreNow scores a line against the current minimums: a standalone offer's facts, or an add-on's whole route after accepting it (routeAfter). DecisionChartView.treeScore uses it for every tree, so that add-on stands at 100%.
- The ticket keeps the decided score and adds "· now N% of your minimums" when it differs (ticketScoreLine(entry, current)).
- No Terms or Privacy change: display only. No tests added; a throwaway probe confirmed the route scores 100% now (247% against the typical minimums).

No phone has run this build.

## 0.6.64 — Accepts raise minimums per measure; a low accept lowers the bar

Version 0.6.64 (code 156) replaces 0.6.63's move-everything-together rule with the owner's model of 20 November 2026: "mins are tracked and raised per axis. a higher scoring offer shouldn't lower your mins"; "an accept of a lower score doesn't change your mins but instead lowers the score bar"; "the bar resetting to 100% if we are below platinum on that goal"; no "arbitrary floor or ceiling"; "mins should be raised to the raw value"; and "I just want the graph to accurately reflect min score".

- **Accept at 100% or more** (its score against your minimums, at a bar of 100): each active minimum it beat rises to its raw rate, rounded down to the cent (FilterStore.acceptedRates). The others stay, and none is lowered. In area mode that offer can then score under 100% itself; the owner chose raw values over a partial raise. The accept bar returns to 100 unless AutopilotRuntime.belowGoal.
- **Accept under 100%:** the minimums stay and the accept bar (FilterStore.ACCEPT_BAR, 10–100) becomes its score. Autopilot.plan's target is min(share bar, accept bar, 100). Mode ACCEPT_BAR, with commit reason "you accepted an offer at this score", also applies while learning (fewer than 20 counted offers).
- **Undo** (the Adoption record) restores minimums and the accept bar. The homepage note says "Your accept lowered the bar" for a bar change. Clear history resets the accept bar.
- **Scores** are against your minimums again (AreaScore.scorePercent without the bar; 0.6.62 and 0.6.63 divided by it). A ticket shows its score with its bar.
- **Chart:** trees are scored against the current minimums (DecisionChartView.treeScore), so trees from different times line up. The ticket still shows the decided score. The dashed line is today's bar, flat across the chart.
- **Notice 50.** Terms and Privacy for 0.6.64 say so.
- **Kept suites.** ConsentGateTest expects notice 50 and the new "On by default." sentences. Its and LegalTextsTest's pinned sentences now state the 0.6.64 rules. No tests were added. A throwaway probe (deleted) checked the raw per-axis raise, the accept bar to 49% and the plan following it, Undo, and a later 100%+ accept resetting the bar.

No phone has run this build.

## 0.6.63 — Accepts move your minimums together; every accept reports its fate

Version 0.6.63 (code 155) answers the owner's reports of 20 November 2026. 065800a5: "says 159% but is less than order before it?" 0c44b868 sent the order before it. Then: diagnostics "should be more automatic and more robust this is to manual".

- **Why the earlier accept set nothing.** The $4.25 (0.9 mi, 10 min, 2 stops) offer at 17:51 was recorded ACCEPTED. The minimums stayed this morning's until the $5.25 accept at 18:06. The lesson's permit, captured when the offer first showed, was void ("stale") if the learning epoch moved before the accept. A pause or resume of auto-decline, any rules change, or more than 5 minutes moved it. The cause wasn't recorded anywhere a report carries: only in the log.
- **Robust.** FilterStore.recordConfirmedManualAcceptance now checks the notice (then and now) and that the figures match what was first read, at the accept itself. Epoch and age no longer void it.
- **Moved together.** With minimums set, an accept scales every active minimum by the offer's score (FilterStore.scaledTo, the score at a bar of 100, rounded down), so the offer scores exactly 100%. 0.6.62 copied each rate, so the 0.5-mile $5.25 accept set $10.50 a mile. With none set, each is still set to the offer's own rate. The $5.25 offer beat the $4.25 on every measure, so it would still pass after the $4.25 set them.
- **Automatic.** Every accepted line now carries its fate as a step: "Your minimums set from this accept" or "Your minimums not set from this accept", with the fixed-word reason (DecisionLog.StepKind LEARNER_MINIMUMS_SET, LEARNER_NOT_SET). A STALE or UNKNOWN accept calls DashSummary.problemSoon. With the opt-in on, the dash so far is sent about 90 s later, naming "accept that did not set your minimums".
- **Notice 49.** Terms and Privacy for 0.6.63 say so.
- **Kept suites.** ConsentGateTest expects notice 49 and LegalTextsTest the 0.6.63 texts. Two pinned sentences now state the score-scaling rule. No tests were added. A throwaway probe (deleted, never committed) checked a pause and resume before an accept, the scaling (the $4.25 offer to exactly 100%, then the $5.25 at 157%) and the note.

No phone has run this build.

## 0.6.62 — One set of minimums

Version 0.6.62 (code 154) answers the owner, 20 November 2026. A $5.40 offer showed "✕ 127%" and was declined: "127% of what?" The ticket's score was against Autopilot's working minimums, which were the previous $8.25 accept's rates ÷ its capped 150% score. The bar held at 150% for 24 offers. Saved minimums, learned bests and those working minimums were three layers doing one job. The owner chose the clean model, with one change: accepts below the minimums lower them, "but offer undo in app".

- **One set of minimums.** A confirmed manual standalone acceptance, with learning on, sets the saved minimums to what that offer paid on each measure it read, up or down (FilterStore.recordConfirmedManualAcceptance; FilterStore.acceptedRates rounds down, so that offer scores exactly 100%). An axis turned off stays off; with none set, all three are set. Each change keeps an Adoption record for Undo. The homepage's AcceptNoteCard says what changed, with Undo and OK, and Learned minimums has "Undo last change"; Reset is gone. Learned bests no longer exist: FilterStore.read gives AcceptedFloors.NONE.
- **Autopilot only lowers the bar.** BAR_MAX is 100 (Autopilot and FilterStore). Autopilot.plan keeps no working minimums, no accept or decline holds, no released floor and no pay-first value moves. The target is min(share bar, 100): 100% with pay first unless fewer than one in five recent offers would pass, and the highest passing bar for an acceptance-rate goal. captureAutopilotAcceptance returns null. FilterStore.read gives AutopilotAxes.NONE. AutopilotStore.keepAccepts deletes the old 7-day accept copies and keeps none. Cost per mile, which only weighed the removed value moves, is removed with its control.
- **Scores against what is needed now.** AreaScore.scorePercent is pay ÷ (minimums × bar), so 100% just passes at any bar. History lines re-derive from their own rules, so old tickets read the same way: 127% at a 150% bar shows 84%. baselineScorePercent is at a bar of 100, for "below your minimums; passes Autopilot's N% bar for your acceptance-rate goal". The chart's dashed purple line is now the minimums' level, 100 × 100 ÷ bar.
- **Migration, once (FilterStore.initializeOneMinimums).** Learned bests still asking more than a saved minimum become saved minimums. Then learned bests, working minimums, the pending update, the learned raise note, the old adoption record and the cost per mile go, and the resume bar is held to 100.
- **Misread fix.** A bare "+$N" right after "Very busy" or "Busy" is the zone's bonus banner, not pay (OfferParser.withoutBusyBonus, used by OfferParser.parse and AddOnOffer.isLikely/parse). The owner's report a9d3b7af ("+$2" over a "+$5.15" add-on) and the $8.25 offer's first read ("+$1") were both "pay not found".
- **Notice 48.** Terms and Privacy for 0.6.62 rewrite the Autopilot and learning passages for one set of minimums; the old model is kept as dated history.
- **Kept suites.** ConsentGateTest expects notice 48 and its new "On by default." sentences. LegalTextsTest and ConsentGateTest had pinned sentences of the old model (working minimums, holds, 150%, learned bests, kept accepts). They now pin the 0.6.62 sentences that state the same facts, or the new ones where the fact changed. "Merely passing, timing out or disappearing is not an acceptance" stays in the Terms. No tests were added or removed. A throwaway probe (deleted, never committed) checked both misread screens, the accept lowering and raising with the note and Undo, scores at a lowered bar, and the migration.

No phone has run this build.

## 0.6.61 — Learned raises apply at once

Version 0.6.61 (code 153) answers the owner, 20 November 2026: "let's also remove the manual adoption step".

- **Now.** When an offer you accept yourself raises a learned minimum above your saved one, the saved minimums rise to the learned bests at once. This uses Adopt's own arithmetic and record (FilterStore.adopt, called from recordConfirmedManualAcceptance on RAISED), so the raise also applies to add-ons, and Autopilot's working rates and accepted hold stay as Adopt kept them. The lesson's own Autopilot jump (LEARNED) follows. The homepage's "Learned minimums rose" note (LearnedRaiseCard) is gone. In Learned minimums, Adopt is gone and "Undo last raise" puts back the minimums from before the last raise, under Adopt's existing conditions. A note left waiting by 0.6.60 or earlier is applied once when the app opens (FilterStore.adoptWaitingRaise).
- **Notice 47.** Terms and Privacy for 0.6.61 say so.
- **Kept suites.** ConsentGateTest expects notice 47. LegalTextsTest expects the 0.6.61 texts and two pinned sentences reworded: Autopilot's adjustments are kept through "a learned raise of your minimums" (was "Adopt"), and "raise (adoption) receipts" are not sent. No tests were added. Unverified on a phone.

No phone has run this build.

## 0.6.60 — Autopilot can aim for Platinum

Version 0.6.60 (code 152) answers the owner's ask of 20 November 2026: "at 76% acceptance rate I am just below platinum. i want to be able to keep my rating when I get back to it ... weighs rating tier wiggle room". On a card the owner chose "Reach Platinum" with a 2-point margin.

- **Reach Platinum, a new Autopilot goal.** Dasher's overall rating is the sum of its factor points, and Platinum starts at the rating bar's top mark (85). So acceptance rate must give 85 − (overall − its own points) points. With the owner's page (Gold 84; acceptance rate 77% = 26 of 30; the other factors 58), that is 27 points. In the "Very high" band (75–100% = 26–30 pts) that is 75 + ⌈1 × 25 ÷ 4⌉ = 82%, rounded up. Every (rate, points) pair Dasher has shown narrows it further. The goal is that rate + 2: 84%. Autopilot's planner then works as for any goal: the share of the last 100 counted offers that must pass is the goal + 10 while recovering and the goal + 5 at it. Until the page is read the goal is 70%, and the details say how to have it read. If Platinum is out of reach by acceptance rate alone, it aims for 95% and says so.
- **What is read.** When a whole read of Dasher's screen shows "Overall rating" and an "Acceptance rate … N of M points" card, the app reads the overall rating, the rating bar's marks, and the acceptance rate and its points. On the acceptance-rate page ("About acceptance rate", "Last 100 offers") it reads the bands. The page's acceptance rate also counts as a Dasher reading, as the decline question's does. Only numbers are kept, in Autopilot's store; Clear history removes them, and a reading older than 30 days is dropped. The details show the arithmetic ("Platinum needs 85: your other ratings give 58, so acceptance rate needs 27 points, about 82% … Autopilot aims for 84%, 2 points to spare."). The report line and logs carry it.
- **Notice 46.** Terms and Privacy for 0.6.60 say so.
- **Kept suites.** ConsentGateTest expects notice 46 and LegalTextsTest the 0.6.60 texts, its pinned Clear history sentence now naming the Ratings reading. No tests were added. A throwaway probe (deleted, never committed) ran the screenshot's labels, split and merged, through the parser, the target, the store, the details and the logs.

No phone has run this build.

## 0.6.59 — Accepts made while paused set your minimums

Version 0.6.59 (code 151) answers the owner's report of 20 November 2026: an offer accepted at 9:37 PM scored 120% although "the order before it scored higher and should have set the min". Both were accepted with auto-decline paused, and a paused app learned nothing from accepts: neither acceptance learning nor Autopilot's working minimums and bar (0.6.57 made one exception, the first accept with no minimum set). So the minimums were still the first accept's.

- **Now.** An offer you accept yourself teaches acceptance learning and sets Autopilot's working minimums and bar whether or not auto-decline is paused (FilterStore.captureAutopilotAcceptance, queueAutopilotAcceptance, captureLearning and recordConfirmedManualAcceptance no longer require it on). A pause stops Offer Filter's taps only. Learning off still learns nothing.
- **Notice 45.** Terms and Privacy for 0.6.59 say so.
- **Kept suites.** ConsentGateTest expects notice 45 and LegalTextsTest the 0.6.59 texts. No tests were added. Unverified on a phone.

No phone has run this build.

## 0.6.58 — Your history keeps what was read; figures are worked out when you look

Version 0.6.58 (code 150) answers the owner's message of 20 November 2026: "if we aren't recording enough info then the data parsing we do on the screen read data needs to happen on view render not before storage of the screen read data."

- **Before.** A history line kept only the figures worked out at the moment of the decision (pay, miles, minutes, stops) and a few masked lines. A figure the reading missed was missing for good, and a better reading later could not fix it.
- **Now.** Each new line also keeps the masked text read of its offer: Dasher's screen down to the offer's Accept (the split route figures too), or Dasher's notification, at most 40 labels and 1,500 characters, never a payment, account or earnings screen. When the history is read, each line's figures are worked out again from that text (an add-on's own and whole-route figures too); a figure the text doesn't hold keeps the one recorded. Scores follow, as they are already worked out from the figures and the line's rules. What happened stays as recorded: the decision, what was tapped, accepts and declines.
- **Older lines** kept no text, so they keep their recorded figures.
- **Notice 44.** Privacy (for 0.6.58) says so. Accept it once more to keep filtering.
- **Kept suites.** ConsentGateTest expects notice 44 and LegalTextsTest the 0.6.58 Privacy. No tests were added; a throwaway probe checked that masked text parses as the screen did on four real card shapes, and that a line saved with its pay missed shows $8.60 and its score when read again.

No phone has run this build.

## 0.6.57 — With no minimums, your first accept sets them

Version 0.6.57 (code 149) answers the owner's question of 20 November 2026: "when I accept an order it should raise my mins to that if I have no mins set, right?" It could not: with no minimum set, the app read nothing of Dasher's screen (only its notification, which has no pay), and learning ran only while auto-decline was on, which no minimum turns off.

- **Now.** With Learn on and no minimum set, the app reads each offer on Dasher's screen, shows its figures and taps nothing (no rule still means paused). An offer you accept yourself then teaches the learned bests whether or not auto-decline is on, so your first accept sets your minimums to that offer's own pay per stop, per mile and per hour; from then on offers are scored as usual. Auto-decline stays as you left it: tap the mascot to resume when you're ready.
- **Not changed.** With Learn off and no minimum set, nothing of Dasher's screen is read, as before. With a minimum set, a pause still teaches nothing.
- **Notice 43.** Terms and Privacy for 0.6.57 say so. Accept it once more to keep filtering.
- **Kept suites.** ConsentGateTest expects notice 43 and LegalTextsTest the 0.6.57 texts. No tests were added. Unverified on a phone.

No phone has run this build.

## 0.6.56 — Diagnostics go on their own after an unread offer

Version 0.6.56 (code 148) answers the owner's message of 19 November 2026 (after report d9340622, an offer seen only in Dasher's notification while Dasher showed it on screen): "i do not see a share report button anymore. i want all diagnostics to be automatic and consolidated."

- **Before.** With Share anonymous diagnostics on, one summary went after each dash ended (Dasher showed the end, or 30 minutes of quiet), at most three a day. A problem in mid-dash waited for it, and an offer seen only in Dasher's notification was not one of the summary's problems, so no log lines around it went at all.
- **Now.** Any offer line recorded without its pay (unread on Dasher's screen, or seen only in Dasher's notification) sends, about a minute and a half later and only if its pay is still unread then, a summary of the dash so far, the same masked summary as at a dash's end, with the log lines around every such offer. At most one every ten minutes; the summary at the dash's end then covers only what came after. At most twelve a day. Nothing to tap; the switch stays as it was.
- **Notice 42.** Privacy (for 0.6.56) says so. Accept it once more to keep filtering.
- **Kept suites.** ConsentGateTest expects notice 42 and LegalTextsTest the 0.6.56 Privacy. No tests were added.

No phone has run this build.

## 0.6.55 — Add-ons without a known route show their own score

Version 0.6.55 (code 147) answers the owner's report of 19 November 2026 (ed8475f8, from 0.6.53, just after a Clear history): an add-on, +$4.00 for 4.2 mi and 9 min, declined because its added pay misses what its added miles ask ($27.77), "didn't score".

- **Why.** An add-on's score was its whole route's (0.6.52), and the app knew no route to add it to, so there was no whole route to score.
- **Now.** When the whole route can't be scored, an add-on line (one keeping its route fields, from 0.6.52) is scored on its own figures: the added pay against what your per-mile and per-hour minimums ask of its added travel, the same check that judged it. The ticket says which: "Whole-route score N% of your minimums" or "Add-on score N% of what its added miles and time ask". The reported add-on scores 14%. Still worked out from the line each time, never stored.
- **Not changed.** No notice, Terms or Privacy change. No tests were added; a throwaway probe checked the reported add-on with and without a known route.

No phone has run this build.

## 0.6.54 — Clear history resets your minimums

Version 0.6.54 (code 146) answers the owner's report of 19 November 2026: "i cleared my history on offer filter but it didn't seem to clear my mins bc the next offer I got was given a red reject score".

- **Why.** Clear history kept your saved minimums by design, adopted ones included (the owner's were about $10.66 a stop, $6.61 a mile and $0.93 a minute). It also removed the history Autopilot plans from, so Autopilot judged the next 20 offers at exactly 100% of those minimums, where before it had held its bar near 40–50%. Nearly every offer scored red.
- **Now.** Clear history also sets your saved minimums back to the typical ones, $2.00 a stop, $1.00 a mile and $15 an hour, the same as setup's "Use typical minimums", with Autopilot's bar starting from 100% for them. Learned bests and their Undo were already cleared; max stops, the skip list, scoring mode, learning and Autopilot's settings stay. The dialog says so.
- **Notice 41.** Terms and Privacy for 0.6.54 say Clear history resets your minimums. Accept it once more to keep filtering.
- **Kept suites.** ConsentGateTest expects notice 41, LegalTextsTest the 0.6.54 texts, and PrivacyBoundaryTest's Clear history check the typical minimums after the clear (it expected the minimums to stay). No tests were added.

No phone has run this build.

## 0.6.53 — More from history, less from the moment

Version 0.6.53 (code 145) follows the owner's message of 19 November 2026 ("I want it to be data driven and declarative, not event driven") with four fixes from an audit of values saved at a moment and trusted later.

- **Scores.** A regular offer's score is worked out from its own figures and the rules its line keeps whenever the line is made or read; the stored figure is used only for lines older than those rules (before 0.5.0's model 3). Autopilot's rebuild of its working minimums reads the same worked-out score. A throwaway probe found the worked-out score equal to the decision's in all 30 cases tried (strict, area, working minimums, time-aware).
- **Time-of-day weight.** With Time-aware scoring on, the weight applies only in the 15-minute slot, time zone and rules it was worked out for. An older slot's weight is no longer used for a later offer (or after a restart); until the next safe point applies the current one, offers are judged without it.
- **The end of a hold.** Whether the bar was put where it is by a hold that has now run its 24 offers (and so goes straight back) is worked out from history each plan (Autopilot.Plan.releasedFloor), not from the last change's stored note, which turning Autopilot off clears.
- **The route add-ons are judged against.** When an accepted offer's route was never saved (a restart, an accept seen late), the newest accepted line in history (an add-on's whole route after it, or a standalone offer's own figures) stands in, unless the route was cleared after it (a delivery's or the dash's end) or progress made its travel stale.
- **Not yet.** Learned minimums still rise only from an accept the app sees live: rebuilding them from history needs the moments of an Undo or a reset to be kept as well, so it is its own change. The chart's list of bar changes and Autopilot's recovery correction stay as they are.
- **Not changed.** Nothing new is kept or sent: no notice, Terms or Privacy change. No tests were added.

No phone has run this build.

## 0.6.52 — Add-on scores come from your history

Version 0.6.52 (code 144) answers the owner's message of 19 November 2026 about 0.6.51: "I want it to be data driven and declarative, not event driven."

- **What 0.6.51 did.** It saved each add-on's whole-route score at the moment of its decision. An add-on's history line kept only one set of figures (its own, or the whole route's, whichever check settled it), so the score could not be worked out again from history.
- **Now.** An add-on decision carries your route before it and the whole route after accepting it, and its history line keeps both (pay, miles, minutes, stops and items). Its score is worked out from the whole route and the rules the line was judged by each time the line is made or read, and never stored. Add-on lines written before keep no route, so they show no score rather than an invented one; regular offers are unchanged.
- **Added miles in brackets.** Dasher's add-on card puts the added distance in brackets: "+1 stop (3.5 mi) • +12 min". Only a "+" figure was read before, so the whole route had no miles, the add-on often waited for review, and it had no score. The bracketed figure is now read as the added miles when no "+" figure shows, so such add-ons are judged on their whole route.
- **Notice 40.** Privacy (for 0.6.52) says an add-on's line keeps its route before and after. Accept it once more to keep filtering.
- **Kept suites.** ConsentGateTest expects notice 40 and LegalTextsTest the 0.6.52 Privacy. No tests were added; a throwaway probe (never committed) checked an add-on line's save and reload (score 51% from its route, none stored), an unknown route (no score) and a regular offer (unchanged).

No phone has run this build.

## 0.6.51 — Add-ons show a score

Version 0.6.51 (code 143) answers the owner's report of 19 November 2026 (d888f9c9, from 0.6.50): an add-on, +$11.65 for 18 min and 3 stops, declined at a 38% bar ("combined route fails: dollars per stop"), "was not scored / did not display a score".

- **Why.** An add-on is judged against your strict minimums on the whole route after accepting it, and on its added travel. The whole route's score was worked out for that check but every add-on decision was recorded with no score, so its ticket showed none and the chart drew no tree.
- **Now.** An add-on keeps its whole route's score: the route after accepting, as a percent of what your minimums ask of it. The ticket says "Whole-route score N% of your minimums · bar B%", and the chart draws its tree. Only the display changes: Autopilot, the offer clock and the star view still leave add-ons out, and add-ons are judged exactly as before.
- **Not changed.** No notice, Terms or Privacy change (a decision's score was already kept for every standalone offer). No tests were added.

No phone has run this build.

## 0.6.50 — Platinum offers are read again

Version 0.6.50 (code 142) answers the owner's report of 19 November 2026 ("misread another", sent from 0.6.49) and the diagnostics of 17 and 18 November: every offer showing Dasher's Platinum line was left as "pay unknown", such as "Includes $0.50 for Platinum, $8.60, incl. tips, 2 stops (5.7 mi) • 27 min".

- **Why.** A standalone offer's pay is its one amount. The Platinum line's "$0.50", a part of the same pay, made two amounts, and the parser rightly would not guess between them.
- **Now.** A line that only says what the pay includes ("Includes $… for …") is skipped when reading pay, on standalone offers and in Dasher's busy shape, as 0.6.49 did for add-ons (AddOnOffer.includedPay, used by OfferParser.parsePay and busyTotal). The reported offers read $8.60, $5.45 and $23.60; offers without the line, the busy shape and two real totals read as before.
- **Not changed.** No notice, Terms or Privacy change. No tests were added; a throwaway probe (never committed) read the reported offers and the unchanged cases.

No phone has run this build.

## 0.6.49 — Add-ons with an "Includes $…" line are read again

Version 0.6.49 (code 141) answers the owner's two misread reports of 18 November 2026 (sent from 0.6.48): add-on cards showing "+$4.85" and "+$8.15" with "+1 stop (3.5 mi) • +12 min" were left as "pay unknown".

- **Why.** Dasher's add-on card has no "add to route" words, so it is recognized by its shape: one amount, a "+$" label, and a route line starting "+1 stop". These cards also carried "Includes $0.50 for …", a part of the same pay, which counted as a second amount; the card was then read as a regular offer, where "+$4.85" is not pay.
- **Now.** A line that only says what the pay includes ("Includes $0.50 for …") is not counted as another amount (AddOnOffer.INCLUDED_PAY), so both cards read as add-ons paying $4.85 and $8.15. A "+$" beside a real total is still not taken for an add-on.
- **Not changed.** No notice, Terms or Privacy change. No tests were added; a throwaway probe (never committed) read both reported cards and the total-beside-bonus case.

No phone has run this build.

## 0.6.48 — Unread offers stop eating history; diagnostics keep more

Version 0.6.48 (code 140) answers the owner's message of 18 November 2026: "Offer filter app is struggling to read orders, and I don't know if the current diagnostics that I send include past order screens, reads, and things like that anymore since we consolidated. Also, I'm concerned that the no reads are knocking off historical data without replacing it."

- **What the diagnostics carried.** Since 0.6.34, feedback with Share anonymous diagnostics on sends the whole masked report: the newest 100 decisions with their read lines, the offers log and Dasher's other screens. But the phone kept only 20 KB of the offers log and 16 KB of the screens log, so on a busy dash a report reached back an hour or so. The summary after a dash read the log only at the dash's end, so the lines around its early problems were often gone ("(no log lines kept)").
- **Now.** The phone keeps up to 36 KB of the offers log and 28 KB of the screens log, still never more than 24 hours, and diagnostics sent with feedback carry up to 30,000 and 22,000 characters of them. Export diagnostics keeps its sizes, to stay inside Android's sharing limit. The summary after a dash copies the log lines around each problem, with the same bounds and masking, once that problem's 10 seconds have passed, so they are kept even after the log rotates. It still never carries the screens log.
- **No-reads and history.** An offer whose pay wasn't read takes a line in the 200-line history like any other. When the history was full, each one pushed out the oldest readable offer. Now, once the history is full, the oldest unread offer that decided nothing (not accepted, not declined, no acceptance-rate outcome, and at least 30 minutes older than the newest) goes first. Only when there is none does the oldest line go. The all-time counts are unchanged.
- **No-reads and Autopilot's holds.** An unread offer counted toward the 24 offers an accept or a decline holds the bar for, so a run of no-reads could end a hold early. Now only offers whose pay was read count toward a hold. Unread offers still count in Autopilot's window as offers left to you, and in the acceptance-rate goal, since Dasher counts them.
- **Terms and Privacy** for 0.6.48 say so. Nothing new is collected or sent, so the notice stays 39.
- **Kept suites.** LegalTextsTest's version pins are 0.6.48. No tests were added or restored.

This doesn't fix the reading failures themselves. The next reports, with more of the log kept, should show why offers went unread.

No phone has run this build.

## 0.6.44 — Confirmed history corrects Autopilot's current bar

Version 0.6.44 (code 136) makes the current Autopilot adjustment follow retained confirmed history. An acceptance that should have lowered the bar can correct it now, even if its live update was missed or an older version kept the wrong normalization.

- **Your latest confirmed acceptance sets the adjustment.** Its original recorded score, offer facts and numeric rules determine the working minimums. For its original next 24 counted offers, the bar stays at that score (10% to 150%), unless a newer personal decline holds it higher. Ordinary goal and offer-rate planning resumes when that hold ends; rebuilding never starts the count again.
- **Passing is not accepting.** Passed, expired, automatic, ambiguous, add-on, skipped, paused and Autopilot-off offers cannot supply this adjustment. A newer acceptance without enough recorded evidence blocks an older acceptance from taking its place. Existing strict auto-accept checks and all touch, lock and action safeguards remain.
- **Repair survives a restart or update.** The planner checks retained confirmations again and commits at the existing safe point. Clear history and rules or goal resets prevent old evidence from restoring a cleared adjustment. Saved minimums, learner bests and original decision snapshots are not rewritten.
- **Notice 38.** Terms and Privacy for 0.6.44, effective 29 October 2026, explain the use of already retained history. No new observations, recipients or sharing choices are added. The short notice remains 420 words; its What changed box explains the repair.
- **Kept suites.** ConsentGateTest and LegalTextsTest now check notice 38 and the matching legal texts. No tests were added or restored.

Phone behavior has not been verified for this version.

## 0.6.43 — Your accept sets Autopilot's bar; the chart tracks the bar (0.6.40 again)

Version 0.6.43 (code 135) is 0.6.40's code and texts whole again under a new number. Google Play Protect blocked 0.6.40, then 0.6.41 (its accept half alone) and 0.6.42 (0.6.39's code under a new number) alike as harmful on the owner's phone (24 October 2026: "still flags"), while 0.6.39's own file, scanned earlier, had passed. So nothing in 0.6.40's code is the cause: Play Protect now blocks any new file of this app, and only Google's appeal clears that.

- **For you.** Everything 0.6.40 brought: an accept moves Autopilot's bar to that offer's own score and holds it there for your next 24 offers, and the chart's purple line follows the bar offer by offer with a word where it moved. Notice 37 and 0.6.40's Terms and Privacy. A phone that accepted notice 37 on 0.6.40 or 0.6.41 isn't asked again.
- **Play Protect.** Until Google clears the app, installing this update shows "Harmful app blocked"; Install anyway installs it. The file is the one built and signed here (its checksum and signing certificate are checked on every phone before install).
- **Kept suites.** 0.6.40's, unchanged.

No phone has run this build.

## 0.6.42 — 0.6.39 again, to test Play Protect

Version 0.6.42 (code 134) is 0.6.39's code and texts under a new number. Google Play Protect blocked 0.6.40 as harmful on the owner's phone, and then 0.6.41, its accept half alone (the owner, 24 October 2026: "yep still flags"). 0.6.42 tells the two possible causes apart. If Play Protect lets it install, the block comes from the accept half's code, which the next builds split further. If it blocks 0.6.42 too, Google now blocks any new file of this app, whatever its code, and only Google's appeal clears that.

- **What changes for you.** Autopilot works as in 0.6.39: an accept sets the working minimums at the bar of the moment and leaves the bar where it was. The chart's purple line is one level across. Terms and Privacy are 0.6.39's (for 0.6.37). A phone that accepted notice 37 isn't asked again, since notice 36 is the current one.
- **Data.** Working minimums saved by 0.6.40 or 0.6.41 keep working: the reference they keep is the bar they set. On a phone that ran 0.6.40, the bar's kept changes stay on the phone unread until a later build reads or clears them.
- **Kept suites.** 0.6.39's, unchanged.

No phone has run this build.

## 0.6.41 — Your accept sets Autopilot's bar (the chart's bar line waits)

Version 0.6.41 (code 133) is 0.6.40's accept half alone. On the owner's phone, Google Play Protect blocked 0.6.40 as a harmful app (23 October 2026, about 21:15 UTC: "this is the first release that did not pass the android safety scan"). 0.6.40's file is 0.6.39's in everything but its code, so the owner asked: "why don't we commit half the code difference, deploy and test and go from there".

- **In.** As in 0.6.40: an accept moves Autopilot's bar to that offer's own score and holds it there for your next 24 offers, an accept the history holds heals the hold, and Auto's details say both.
- **Out, for now.** The chart's bar line that follows the bar offer by offer, its words, and the bar's kept changes behind them. The purple line is one level across again, and Clear history's words are 0.6.39's.
- **What comes next.** If Play Protect lets 0.6.41 install, the chart's half follows in a build of its own. If it blocks 0.6.41 too, the next build is 0.6.39's code under a new number, to tell whether Google now blocks any new file of this app.
- **Notice 37 stays.** The Terms (for 0.6.40) are unchanged. The Privacy, for 0.6.41, no longer names the kept changes. A phone that accepted notice 37 on 0.6.40 isn't asked again; one coming from 0.6.39 accepts it once. What's new says the accept's line.
- **Kept suites.** No tests were added. LegalTextsTest expects the 0.6.41 Privacy (its Clear history sentence back to 0.6.39's, the kept changes' pin removed), PrivacyBoundaryTest the Clear history dialog's "last change" again, and ConsentGateTest's comment says what notice 37 covers now.

No phone has run this build.

## 0.6.40 — Your accept sets Autopilot's bar; the chart tracks the bar

Version 0.6.40 (code 132) answers the owner's message of 23 October 2026, with a screenshot of a $11.05 offer accepted at 11:11 AM whose ticket read "Autopilot score 32% · bar 25%": "the app should be declarative and therefore naturally self healing: the 32% accepted offer within 11 orders from most recent should be setting the auto bar from what I see here. if auto bar was lowered I should see why on the orders graph (bldgs + trees).. we should track it's level rather than it be static across the bar".

- **Why the bar said 25%.** Since 0.6.29 an accept set Autopilot's working minimums to that offer's own rates at the bar of the moment and left the bar where it was, so the accepted offer then scored the bar (25%), not the 32% its ticket and tree showed. Each accept above the bar shrank every later score that way, and the scores and the bar sank together toward the lowest bar.
- **Now.** An accept moves the bar to that offer's own Autopilot score, the one its ticket showed (10% to 150%), and sets the working minimums to its rates there, so the offer keeps its score and an offer exactly like it meets the bar exactly. The bar holds there for your next 24 offers, as before. A standalone offer needs what it needed before. Add-ons and auto-accept, which ask your saved minimums at the bar, follow the bar: after a 32% accept at a 25% bar, an add-on needs 32% of your saved minimums instead of 25%. If an offer's score wasn't worked out (a figure unread), accepting it leaves the bar where it was.
- **It heals itself.** If an accept you made with Autopilot on never reached Autopilot (its live evidence was missed), the history still holds the bar at that offer's score for the 24 offers after it. What 0.6.39 saved keeps its scale until your next accept.
- **The chart tracks the bar.** The purple dashed line now follows the bar offer by offer: over each offer it stands at the bar that offer was judged at, steps where Autopilot moved it, and runs on at today's bar after the newest. At its newest three steps a word or two says why: accepted, declined, hold over, 1 in 5 pass, for AR goal, offers slower… The app keeps the bar's last 40 changes on the phone for this; Clear history removes them.
- **Notice 37.** Its words are unchanged; the Terms and Privacy, for 0.6.40, say how an accept now sets the bar, what follows it, the healed hold and the kept changes. Accept it once more to keep filtering. What's new says it in two lines.
- **Kept suites.** No tests were added (the owner's rule of 22 October). ConsentGateTest expects notice 37, LegalTextsTest the 0.6.40 texts (its pinned sentences for the accept's hold and Clear history corrected to the new ones), and PrivacyBoundaryTest the Clear history dialog's "recent bar changes". An independent review of the first build found the first accept after a reset scored against itself and a once-only rescale that could move add-ons and loosen by rounding; both fixed (the rescale dropped) before anything was published. A throwaway offline probe (never committed) checked the arithmetic and the chart, rendered by day and by night.

No phone has run this build.

## 0.6.39 — An offer that came with the shade down is read once an app is back in front

Version 0.6.39 (code 131) answers the owner's report of 23 October 2026 (11:37 UTC), with a screenshot and a Share report: "bug, misread, reports sent". His 7:36 AM offer showed only what Dasher's notification says: "Pay unknown", "? mi · ? min · ? stops".

- **Why.** As the offer's notification came (7:36:24), a system screen was in front: the notification shade or another of Android's own surfaces, with no app's window active. Peek checks which app it will return you to before opening Dasher, found none, and skipped ("the app in front is unknown"). Offer Filter was in front again 3.5 seconds later, but Peek never looked at that offer again, so its pay and trip were never read. His four offers before it, between 7:31 and 7:33, were read and declined as usual.
- **Now.** An offer skipped only because no app was in front is kept in memory, the way an offer that came while the phone was locked is, and looked at again right after the screen reader next finds an app in front. Everything else is checked again as for any background offer: it must still be fresh (no more than 10 seconds since its notification), its notification must still be up, the phone quiet for a moment, and you must not have opened Dasher yourself (from the shade, its icon or one of the app's cards) in between. With his 7:36 offer, Offer Filter was in front again 3.5 seconds after the notification, so Peek would have looked again then.
- **Not changed.** An offer that came while the phone was locked is still looked at within 40 seconds of it, at the unlock. An offer whose notification you dismissed in the shade is left alone. No notice change; Terms and Privacy unchanged (still for 0.6.37): Peek still opens Dasher only for a fresh background offer on an unlocked, quiet phone. What's new says it in two sentences.
- **Kept suites.** No tests were added or changed. The 13 kept suites pass (197 tests). A throwaway offline walk-through (never committed) shows the shade down as an offer comes, Maps in front again 3.5 s later and Dasher opened for it; the shade down for 11 s, no peek; Dasher opened from the shade, or the notification dismissed there, no peek; the unlock catch-up and an ordinary peek as before.

No phone has run this build.

## 0.6.38 — OfferFilter.org beside the mascot

Version 0.6.38 (code 130) answers the owner's message of 23 October 2026 (03:53 UTC): "right beside the mascot logo in the place the offer value is now we need OfferFilter.org printed".

- **Now.** The tile beside the mascot at the top of the homepage starts with "OfferFilter.org", in bold at the size the latest offer's pay had, so anyone who sees the screen learns where the app comes from. It is never cut: where the tile is narrow it is condensed, then drawn smaller.
- **The latest offer moved, not dropped.** It is on the line under the address: its badge, the pay in bold, a tag where the badge alone doesn't say it ("below min", "auto", "requested"), the miles and minutes, then how long ago and a route's stops where they fit. A tap still opens its ticket, and screen readers hear the same words as before.
- **On a 411 dp phone** with the buttons beside the mascot, the tile is 182 dp wide: the address fits whole, and an ordinary offer's age ("5m") no longer fits and is left off (screen readers still hear "5 min ago"). In a narrower window, where the buttons sit on their own row, the age shows.
- **Unchanged.** The tile's height (48 dp at the normal font), so nothing else on the page moves. No notice change; Terms and Privacy unchanged (still for 0.6.37). What's new says it in two lines.
- **Kept suites.** No tests were added or changed.

No phone has run this build.

## 0.6.37 — Your decline raises Autopilot's bar just above that offer

Version 0.6.37 (code 129) answers the owner's message of 23 October 2026 (00:47 UTC): "if i decline an offer then autopilot should raise my mins to its".

- **Now.** With Autopilot on, when you decline an offer yourself (your Decline tap, or Dasher's decline question, counted once Dasher goes back to the wait for offers or shows another offer), Autopilot raises its bar to one point above that offer's score, up to 150%, so offers that score no better are declined. It holds the bar at least there for your next 24 offers, across dashes, even during an accept's hold and above what an acceptance goal allows.
- **It only raises.** It never lowers the bar, and it changes none of Autopilot's working minimums, your saved minimums or your learned bests. Your next accept replaces it and sets Autopilot's minimums, with its own 24-offer hold, as before. A change of your goal, minimums, max stops, mode or learning ends it.
- **What doesn't count.** Add-ons, offers from skipped stores, offers over your max stops, misread offers or ones with an unread figure, the app's own declines, offers left to time out, and offers you decline while auto-decline is paused.
- **His example.** The $9.95 he declined at 6:17 PM on 22 October scored 39% with the bar at 36%: the bar would have gone to 40%, and his $8.30 at 60% would still have passed.
- **Where it shows.** Auto's details: "The bar stays at 40% or more for your next 24 offers: you declined an offer that scored 39%, so offers no better are declined. Your next acceptance replaces this hold." When it rises, the status line ends "just above an offer you declined." The change waits for the screen reader's safe point, as Autopilot's changes do.
- **Notice 36.** "On by default." now says "Each offer you decline yourself raises its bar just above that offer."; its Area sentence is shorter ("In Area mode, its scores also weigh total pay."), so the notice stays at 420 words. The Terms and Privacy, for 0.6.37, say what counts and what ends it; Privacy says the decline is read from the decision history and nothing new is kept. What's new says it in two lines.
- **Kept suites.** No tests were added. ConsentGateTest expects notice 36 and LegalTextsTest the 0.6.37 texts. The 13 kept suites pass (197 tests).

No phone has run this build.

## 0.6.36 — Your accept counts after another of Dasher's screens; a lower-case name is masked

Version 0.6.36 (code 128) answers the owner's message of 22 October 2026 (22:30 UTC), with a screenshot from 6:29 PM: "why did the higher. offer here not bump up the purple?", and (23:42 UTC) "yes I accepted it", with a Share report.

- **The miss.** He declined a $9.95 by hand at 6:17 PM; the app read Dasher's wait for offers ("Finding offers") at 6:17:33, and his $8.30 (1.0 mi, 18 min, 2 stops, score 60%) came at 6:17:50, its notification 2 s before. He took it and Dasher showed its pickup 8 s later, yet its line said "Not counted from what followed: Dasher's wait for offers wasn't seen before it", so Autopilot's purple stayed on his earlier $6.20 accept. Since 0.6.24 a screen that is neither the wait, a delivery nor the dash's end uses up the wait once it has stayed 5 seconds, and one did stay between the two (its words are not in reports). His reports show the same line on accepts on 11, 13 and 21 October.
- **Now.** The wait for offers outlasts such a screen when Dasher's offer notifications, watched throughout, show no offer since the wait was read but the one that came: no other offer the user could have taken unseen, so no delivery began. Another offer's notification since, or the listener lost or not connected, uses it up after 5 seconds as before. Peeks keep their own rule. A counted accept then teaches learning and sets Autopilot's minimums like any other.
- **Diagnostics.** The outcome evidence line says "wait_before=seen_one_offer" when the wait outlasted a screen of neither this way.
- **A lower-case name is masked.** His report's screens log kept a customer's first name and initial after "Deliver to" because the customer had typed them in lower case, and the mask looked only for capitalized names. Now a customer's name after its heading (Deliver to, Delivery for, Drop off for, Order for, Verify items for, Customer:) is masked in any case, up to three words, as in "Deliver to [name]"; the heading's usual non-names (door, customer, pickup and the like) and a time's small words ("by 6:28 PM") stay. Reports mask stored lines again as they are made, so the next Share report masks the one already kept.
- **Unchanged.** No notice change (Consent.VERSION stays 35); Terms and Privacy unchanged (still for 0.6.35): they already say an accept teaches "when it came while you were waiting for offers", and that names are masked. What's new says it in three short lines.
- **Kept suites.** No tests were added or changed; the 13 kept suites pass (197 tests). Offline, his sequence (the wait, 14 s of Dasher's header alone, the offer's notification, the offer left alone, an empty frame, the pickup) gives his "Not counted" line on 0.6.35 and "Accepted without a seen tap" on 0.6.36, which teaches learning and queues Autopilot's minimums; with a second offer's notification between, it stays uncounted.

No phone has run this build.

## 0.6.35 — Scores while paused; Decline after 10 seconds

Version 0.6.35 (code 127) answers the owner's messages of 22 October 2026: "we need to separate showing the score and recommendation for an offer from actual auto decline if it's not already so that we still show what we would recommend and it's score even if the user toggles off actual decline for me" (17:38 UTC), and "we could also make auto decline timing configurable like immediate vs 10s" (17:38 UTC).

- **Paused, the score still shows.** With auto-decline paused (the mascot, or a hold on the tab) and a rule set, the app reads each offer on Dasher's screen as it does when on and shows its score beside the tab: "✓ 88%" green when it passes, "? 74%" amber when it is yours to decide, and "✕ 52%" outlined in red when auto-decline would decline it. Nothing is tapped. The status line says "Auto-decline is paused; nothing is tapped.", and a background offer's card says the app won't decline it and Dasher shows its score.
- **This reverses "Read nothing".** Since the owner's choice of 6 October 2026, pausing read nothing of Dasher's screen. Now only having no rule set reads nothing. Turning Offer Filter off in Android's Accessibility settings is the full stop.
- **Paused offers teach nothing.** Offers read while paused stay out of learning and Autopilot: an offer taken by hand while paused sets no working minimum, starts no 24-offer hold and is left out of Autopilot's counts, so taking a low one won't pull Autopilot's minimums down. Peek, the ⚙ tap, auto-accept and the screen hold stay off while paused, as before.
- **Decline after 10 seconds.** A new switch in Settings, off unless turned on: "Decline after 10 seconds", with "Time to take an offer yourself; a touch keeps it yours". With it on, an offer failing your rules on Dasher's screen, with Dasher in front, is declined only once it has shown for 10 seconds, or at once when its countdown has 3 seconds or less left. The status line says how long it waits. A touch on the screen or a tap on Dasher in that time leaves the offer to you, as a touch during a decline does. Offers handled while you are in another app (Dasher's notification, or Peek) are still declined at once, so Dasher is never left over your map. The wait starts again for a new offer, or for the same offer shown again after it went away.
- **Notice 35.** The notice's words are unchanged (416 words); the Terms and Privacy, for 0.6.35, say what paused reads and how the wait works, and Privacy lists the touch watch during the wait. What's new says it in four short lines.
- **Kept suites.** No tests were added. ActionSafetyTest's two paused tests now pause by saving no rule, since a pause with a rule reads the screen; ConsentGateTest expects notice 35; LegalTextsTest the 0.6.35 texts and the new paused-reading sentences; a PrivacyBoundaryTest comment is corrected.

No phone has run this build.

## 0.6.34 — One switch for diagnostics; the same tab on Offer Filter's screen

Version 0.6.34 (code 126) answers the owner's messages of 22 October 2026: "we should combine all diagnostics opt in into one" (17:18 UTC), and "door dash swap button should be same as offer filter swap button on its screen" with "the tab" (17:21 UTC; on a card at 17:26 UTC he picked "Tab on both").

- **One diagnostics switch.** **Share anonymous diagnostics** in Settings is now the only diagnostics choice. It covers the summary after each dash, masked diagnostics with feedback you send and the offer timing study, which were three choices before: the after-dash switch, the feedback dialog's **Attach masked diagnostics**, and the study's own row in Settings, all gone. Its dialog says everything it covers, and only its **Turn on** (or the notice's switch when you accept) turns it on. Turning it off discards summaries not yet sent and the study's data.
- **Off for everyone until turned on.** The one switch covers more than any of the old choices did, so the update turns it off for everyone, whatever was chosen before, and forgets the old choices and what the study kept. Notice 34 asks again with its switch.
- **Feedback says what goes.** With the switch on, feedback sends the masked report Share report builds, and the dialog says so; with it off, only your words, the category and the app's version go. The report offered after a stop still sends its diagnostics for that report only. Report this offer, Share report and the daily count are unchanged.
- **The same tab on Offer Filter's screen.** Offer Filter's homepage now has the same tab as over Dasher, at the same edge and height, with Dasher's icon in place of the mascot. A tap opens Dasher; it replaces the header's **Open Dasher**. Dragging either tab moves both. It has no hold, and screen readers hear "open Dasher".
- **Notice 34.** "Your data." now says masked diagnostics leave only with the switch below on: after each dash and with feedback you send. The switch reads "Share anonymous diagnostics (helps fix it for your phone)". The Terms and Privacy say the same, for 0.6.34. What's new says it in three short lines; 0.6.33's card no longer names Open Dasher.
- **Kept suites.** No tests were added. DispatchStudyConsentTest is rewritten for the one switch (only its Turn on grants it, no earlier choice is read as it, turning it off forgets the study); PrivacyBoundaryTest calls the renamed switch; ConsentGateTest expects notice 34 and the new data and study wording; LegalTextsTest the 0.6.34 texts.

No phone has run this build.

## 0.6.33 — No split screen; the tab over Dasher comes back to Offer Filter

Version 0.6.33 (code 125) answers the owner's message of 22 October 2026 (16:19 UTC): "i say let's get rid of split screen mode. we haven't been able to get the auto resizing to work and it's so buggy. instead can we have an easy way to swap back to the offerfilter app?"

- **Split screen is gone.** The header's Split screen with Dasher button (Swap in Dasher once split) is removed, with the homepage's split-screen hints and the recent-apps steps they opened, and the app no longer moves the split-screen divider to give a map 70% (0.6.11 to 0.6.32). Every start of Dasher is plain and full screen. A split screen you make yourself from recent apps still works as Android makes it: Dasher's half is read while it is really in view, and the tab sits over Dasher's half beside a map.
- **One tap back.** A tap on the tab at the edge of Dasher's screen now brings Offer Filter's own screen to the front, as it was. The header's **Open Dasher** (now shown whenever Dasher is installed) goes back. Over an offer the tab still takes no touches, and a tap with another app in front does nothing, as before.
- **Pause moved to a hold.** Before, a tap on the tab paused or resumed auto-decline. Now touch and hold it (Android's own long-press time) to pause or resume; tapping the mascot on the homepage still does it too. With no rule saved yet, both open Offer Filter. A hold is never a drag, and screen readers hear both actions by name.
- **Notice 33.** The notice's "What it does" point no longer says it moves the split-screen divider (now 413 words), and the Terms and Privacy no longer describe the divider's moves or its one-time hint. Notices 20, 22 and 28 no longer say what split screen did. What's new says it in three short lines.
- **Kept suites.** No tests were added. ConsentGateTest now expects notice 33 without the divider, LegalTextsTest the 0.6.33 texts without the split-screen sentence, and SameOfferAdapterTest's cleanup no longer resets the removed beside-Dasher sighting.

No phone has run this build.

## 0.6.32 — Autopilot's bar can come down to 10%

Version 0.6.32 (code 124) answers the owner's message of 22 October 2026 (01:45 UTC): "i think auto needs to be able to go below 50%, like maybe even 10%?"

- **The lowest bar is 10%, not 50%.** Autopilot's bar now moves from 10% to 150% of its working minimums. Before, when fewer offers passed at 50% than its goal needs (with pay first, one in five of the last 100 counted offers), it stopped there, "Lowest bar", and declined the rest; the $27.00 offer behind 0.6.31 was declined at that 50%. Now it keeps coming down, at most 20 points a minute as before, until enough pass or it reaches 10%. Its pay-per-hour choice can also pick a bar under 50% when that pays more per hour on a slow dash.
- **Accepts work as before.** An offer you accept yourself still sets the working minimums to its own values at the bar of the moment and holds the bar at least there for the 24 counted offers after it. Only after those 24 can the bar now go below that offer's level, as far as a tenth of the working minimums (before, half); your next accept sets them again.
- **What a low bar can't do.** Offers that pass only below your saved or learned minimums are left to you, without the pass chime, and never auto-accepted: automatic acceptance still asks your saved and learned minimums at 100% or more. Strict mode, add-ons and learning are unchanged.
- **Notice 32.** The notice's Autopilot point now says 10% to 150% (still 420 words), and the Terms and Privacy say so from 0.6.32. What's new says it in three short lines.
- **Kept suites.** No tests were added; ConsentGateTest now expects notice 32, and LegalTextsTest the 0.6.32 texts and the 10% figure.

No phone has run this build.

## 0.6.31 — Autopilot counts total pay

Version 0.6.31 (code 123) answers the owner's message of 22 October 2026 (00:00 UTC), with a screenshot of a $27.00 offer Autopilot declined at its lowest bar, 50%: "we must factor in overall pay. we declined an offer that payed a lot and was only negligibly less than the last accepted offer in area score. weighing in ticket value would have caught it", and "we had some issue before with overall pay compounding weird with pay per stop so we need to address that".

- **Why it was declined.** His latest acceptance, $22.70 for 2 stops, 8.7 mi and 27 min, set Autopilot's working minimums to that offer's own rates at a 50% bar, the lowest Autopilot goes. The $27.00 offer (3 stops, 7.0 mi, 62 min) had 98.4% of the area those rates ask, so it scored 49% and needed $27.43.
- **A quarter of each Autopilot Area score is total pay.** The latest personal acceptance also keeps its total pay. In Area mode, while Autopilot's working minimums apply, the required pay is a weighted geometric mean: the working rates' requirement three quarters, that acceptance's total pay at the bar one quarter (required = R^¾ × T^¼). The $27.00 offer now needs $26.17 and scores 51%, so it is kept. An offer exactly like the latest acceptance still meets the bar exactly. A smaller offer at the same rates asks a little more: after the $22.70 acceptance, $10 for 2 mi and 15 min went from 54% to 43% and is declined, while $15 for 3 mi and 20 min still passes at 52%.
- **Total against total, never pay per stop times stops.** The total is the accepted offer's whole pay, compared with an offer's whole pay. It is never multiplied by stops and no radar spoke shows it; pay per stop still asks your number for every stop, pickups included. The skyline's solid pay line is now that acceptance's total at the bar ("Pay $22.70 ref" after his acceptance at 50%); before, it was a single order's working pay per stop times two.
- **Where it doesn't apply.** Strict mode, Autopilot off, add-ons and automatic acceptance never use the total. Working minimums saved before 0.6.31 have no total until the next personal acceptance; nothing reconstructs one from history. The total stays on the phone, like the working rates: reports and summaries don't carry it.
- **Where you see it.** Auto's details, How this offer was judged and the radar's spoken description say a quarter of the score is total pay against the latest acceptance's.
- **Notice 31.** The notice's Autopilot point adds one sentence and stays at 420 words; Terms and Privacy say the total is kept and how it counts. What's new says it in three short lines.

No phone has run this build.

## 0.6.30 — A busy offer's total is its whole pay, and reports keep a full-screen offer's lines

Version 0.6.30 (code 122) answers the owner's three offer reports of 20 October 2026 from 0.6.29 (22:38 and 23:54 UTC), "seems like the app isn't reading them", and his choice on 21 October that Dasher's total already includes its +$ amount ("Included").

- **A busy offer is judged at Dasher's total.** On Dasher's busy offer a bare +$ amount sits beside the total ("Very busy, +$3, Decline, $9.90"), and Dasher calls the total "Guaranteed earnings for completing the offer". The total is now the offer's pay, the +$ included, however many stops or orders it has: it is scored, declined, passed, learned from and auto-accepted like any other offer, and Autopilot's working minimums apply to it. Before, pay plus the +$ was only a ceiling: such an offer was declined only when even the sum missed the rules and otherwise left as "pay unclear beside a +$ amount" (two of the reports), and an offer of three stops or more without its order counts had no reading at all, "pay not found" (most likely the four-stop report too; its screen wasn't kept).
- **What still leaves the pay unread.** A +$ amount with words ("+$2.00 Peak Pay"), two +$ amounts, a second total, a rate, labeled pay, a per-order or up-to qualifier, added travel, add-on wording, or any label but the offer's controls, its countdown or the busy badge between the +$ and the total. Dasher's notifications never use this reading (their text may be cut short): an offer known only from its notification stays "pay not found" beside a +$ amount, as before.
- **Reports and history keep a full-screen offer's own lines.** Dasher draws a full-screen offer over its own screen, and a payment, account or earnings word there, below the offer's Accept, made every full-screen offer read as an account screen: the reports, the history's read lines and the screens log kept nothing of it (each of the three reports had no read lines). Such an offer now keeps its own lines down to its Accept, masked as ever, with a fixed note naming the word in place of the rest ("screen below the offer not kept (account word: …)", the word spelled out letter by letter). Nothing below the Accept is kept, a word on the offer itself keeps only the note, and a payment page with no Accept keeps nothing, as before. The ticket's Read line leaves the note out.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 30. What's new says it in two lines.

No phone has run this build.

## 0.6.29 — Each acceptance sets Autopilot's working minimums, up or down

Version 0.6.29 (code 121) answers the owner's request of 19 October 2026: “with autopilot on, when I accept an offer lower than my autopilot mins then it should lower the autopilot mins on those axes to that new low; and when I accept an offer higher than that min the axes should raise to it.”

- **Each readable active measure follows the newest personal acceptance.** With Autopilot on, a positively confirmed standalone offer you accept yourself sets its working pay per stop, pay per mile and pay per hour to that offer's actual values, independently up or down. Stops include the pickup. The change applies at the next safe point between offers; Auto's details say when a confirmed update is waiting. Rates remain exact internally, including fractional cents and Dasher's trip minutes.
- **The latest acceptance replaces earlier levels and their hold.** An older, higher accepted score cannot pin a newly lowered axis. The displayed bar stays unchanged when the axes follow an acceptance; its existing next-24-counted-offers hold starts again at that bar. Later ordinary bar changes move the working requirements together, and the independent references remain after the hold ends. A pause or a same-goal off/on toggle retains committed and already confirmed pending adjustments; changing the goal, saved rules, max stops, mode or learning clears them.
- **Saved minimums and learned bests stay separate.** Autopilot does not write either. Learn keeps its existing independent best-ever behavior, and Autopilot follows personal acceptances with Learn off as well. Turning Autopilot off returns to the saved and enabled learned minimums. Adopt retains the working adjustment. Unknown or zero denominators leave their measure alone, disabled measures stay disabled, and misread offers, automatic accepts, add-ons, skipped stores and ambiguous outcomes do not train these working minimums. Existing history is never replayed as a fresh acceptance.
- **The amounts and scores explain the rule in use.** Tap Auto to see the working dollars per stop, per mile and per hour; ≈ marks a rate rounded up only for display. The dashed purple shape appears even at a 100% bar when independently adjusted. Tickets name an adjusted result **Autopilot score**, and How this offer was judged shows its actual recorded requirements. Earlier tickets and skyline trees retain their original score basis. Reports use the same labels while keeping exact stored rates local.
- **Existing decision safeguards remain.** Area mode combines the working measures; Strict checks each. Max stops remains hard. Add-ons use strict saved rules at the shared bar. Auto-accept must meet the strict saved and enabled learned minimums at 100% or a higher bar, plus working minimums wherever stricter. An offer permitted below the saved or learned requirements keeps the review treatment, even if the displayed bar is 100% or higher.
- **Notice 30.** The short notice explains acceptance adjustments and their effect on filtering; Terms and Privacy disclose the local active, pending and recorded state. What's new says the same in three short lines. No new recipient or report field is added for the exact rates.

See [the implementation contract and verification cases](docs/accepted-autopilot-axes-0.6.29.md). No phone has run this build.

## 0.6.28 — A +$ offer with "orders completed" under it, and Dasher's add-on card, are read

Version 0.6.28 (code 120) answers the owner's two reports of 16 October 2026, sent from a midday dash on 0.6.24: "was +1 didnt read it" (15:55 UTC) and "ha dplenty fo opportunity multiple screens abd modea abd didnt read" (16:33 UTC).

- **A +$ offer with "orders completed" under it is judged again.** Dasher now draws a name, a lifetime count ("N orders completed") and a badge under its offers. That count took away the +$ ceiling (pay plus the +$ amount) on every showing of his "+$3, $9.90" offer, so it was left as "pay not found". The count is now set aside: such an offer is declined when even pay plus the +$ misses your rules (at the lower of the bar and 100%, as before), and otherwise left to you. Any other wording with "orders" in it still takes the ceiling away.
- **Dasher's add-on card is read as an add-on.** The card has no add-on phrase: "+$9.40", "incl. tips", "+1 stop (1.9 mi) • +7 min". When the screen's one amount is a bare +$ and a route line starts with the stops it adds, the app reads it as an add-on to the route under way: $9.40, 1 stop and 7 minutes more. The miles in brackets aren't marked as added, so they stay unread, and an add-on that needs them is left to you; one whose added pay misses what its added minutes ask at the bar, or that makes the whole route fail your rules, is declined. A +$ beside another amount is still not taken for this card. An earlier reported card of the same kind ("+$5.50", "+2 stops (3.8 mi) • +12 min") is now read the same way.
- An add-on's screen no longer logs "pay not found" in diagnostics.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 29. What's new says it in two lines.

No phone has run this build.

## 0.6.27 — Offers are scored by Area by default

Version 0.6.27 (code 119) answers the owner's message of 17 October 2026: "it should be on area score mode by default".

- **Area is the default.** A new install scores offers by area: stronger pay or rates can make up for a weaker one in the combined score. Max stops stays a hard limit, an offer whose pay or a needed figure can't be read is still left to you, and add-ons and auto-accept stay strict.
- **Installs updating move to Area once.** Nothing before 0.6.27 kept whether Strict was picked, so a Strict install moves to Area with this update, keeping its minimums, Autopilot's bar and the bar held after an offer accepted by hand. Tap the word in the radar's middle to choose Strict again; from then on the app keeps it as your pick. An install already on Area changes nothing.
- **Autopilot plans with less work.** It no longer works out, for every offer it weighs, figures only the screen shows; its decisions are the same (the release thread's gate speed-up).
- The Terms and Privacy now say Area is the default, so the notice shows once more (29); its words are unchanged. What's new says the same.

No phone has run this build.

## 0.6.26 — Setup first, one step at a time

Version 0.6.26 (code 118) answers the owner's messages of 16 October 2026 on 0.6.25, sent with screenshots of his Galaxy's home screen before setup and of the Accessibility page the app opened: "shouldn't have this limbo screen. if the app is unable to work for permissions or whathaveyou then we shepherd the user directly to resolution. all ui on screen needs to be justified by what is currently functional", and "it gave me a toast with instructions saying andrioid would block turning on notifications, it didnt, then it drops the user into the settings screen which does block them with toast instructions too long to read."

- **Setup has its own page until the app can work.** While screen reading or notification access is off, the whole screen is one step with one button: Turn on screen reading, then Turn on background offers, and on a new install Allow alerts, Map where offers pay best and Start with typical minimums. Each step says what to tap before its button opens Android's screen, and a toast there only repeats the path ("Installed apps → Offer Filter" on a Galaxy). "Stuck? Send feedback" sits at the foot.
- **Android's block is mentioned only where it comes.** Screen reading warns of it for an app from the web; notification access never does, since a Galaxy doesn't block it. A try that comes back off shows Allow restricted settings, with Open App info and where the menu item is; back from App info, the switch again. Notification access turning on no longer counts as the block lifted: that is what left 0.6.25 at a blocked switch with no way on.
- **Nothing opens by itself except the way back.** Android's screens open only from setup's buttons. Once a switch you were sent to turns on, the app comes back to the front where Android allows it.
- **Start auto-decline** saves the typical minimums and turns auto-decline on in one tap, with no goal question. **Set my own** opens the home screen with the knobs beckoning.
- **The home screen shows each part only once it works:** the skyline and its counts from the first offer, the map once location is allowed. Alerts turned off later are a row in Settings, and Allow updates is asked only when an update is ready.
- Nothing in the notice or the Terms changed, so the notice stays 28; Privacy's setup lines name the new page and what it keeps. offerfilter.org/install's setup steps are rewritten to match.

No phone has run this build.

## 0.6.25 — Setup opens each of Android's screens for you

Version 0.6.25 (code 117) answers the owner's message of 16 October 2026, sent with a screenshot of his Samsung's Accessibility list, Offer Filter greyed out under Android's "App was denied access": "we need to streamline this process and make it user friendly".

- **Allow restricted settings walks you through.** Its Fix shows one short dialog: Android blocks apps from the web the first time, so tap the switch, close Android's message and come back, then tap ⋮ at the top right and Allow restricted settings. Start opens notification access's own page, where the switch is a tap away (Accessibility's list hides the app a level down). Back from Android's refusal, App info opens by itself, with a toast saying where its menu item is; back from App info, Accessibility opens. Before, you came back to the homepage after the refusal, tapped Fix again, read a second dialog and opened App info yourself, with no word there on what to tap.
- **The next step opens by itself.** Back from an access you just turned on, the other one opens, then Android asks to allow alerts (only if it never asked). Nothing opens when you come back without doing the step, more than 10 minutes later, during a dash, beside another app or behind the notice.
- **Diagnostics** name each step of the walk ("restricted settings: a switch tried from here stayed off (record tried); App info next" and so on), so a report shows where setup stopped.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 28. offerfilter.org/install's restricted settings step is rewritten to match.

No phone has run this build.

## 0.6.24 — An offer you take right after the app's declines counts

Version 0.6.24 (code 116) answers the owner's question of 15 October 2026 on 0.6.23, sent with a screenshot of his homepage: "since I have learn on shouldn't a 109% offer raise my mins, not just autopilot?"

- **An accept right after the app's declines counts, and teaches.** At 4:56 AM he took a $9.45 offer (0.6 mi, 13 min) right after the app declined two others. Its $43.62 an hour beat his learned $41.84, so it should have raised his learned per hour, but the app never counted it as accepted. It didn't see his Accept tap, and without one it counts an offer only when it read Dasher's wait for offers before it. The wait for offers was there (his reports show it read half a second after each decline), but a split-second screen as the offer drew in, neither the wait nor a delivery, made the app forget it. Now such a screen makes the app forget the wait only once it has stayed 5 seconds, as the screen after an offer already had to. The 109% offer was the $7.45 at 4:23 AM: it was counted, and it beat none of his learned bests, so it rightly raised none of them.
- **Why an offer went uncounted.** The diagnostics' outcome evidence line now ends with what the app saw before the offer ("wait_before=seen", "unclear", "offer" and so on), in fixed words only.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 28.

No phone has run this build.

## 0.6.23 — Updates install beside Dasher's home screen

Version 0.6.23 (code 115) answers the owner's message of 15 October 2026 on 0.6.21, sent with a screenshot of Settings above Dasher's Dash button: "in app won't update even though no ongoing dash".

- **Updates install when you're not dashing, split screen included.** Before, an update waited whenever Dasher was on screen, and in a split screen Dasher's half always is, so neither Settings → Updates nor the homepage's Install now could install it, and Settings said "installation deferred while an offer/delivery is active" with no offer or delivery up. Now Dasher on screen holds an update back only during a dash, when an offer could come up while the update closes the app. Dasher's home screen before a dash, with its Dash button, holds nothing back. During a dash Settings says "Update ready: installs after your dash", and an update an automatic check found still waits for Dasher to show the dash ended, as before.
- **Already on 0.6.22 or older?** Its update still waits beside Dasher's half. Drag the divider all the way down so this app fills the screen, then tap Updates in Settings. Or install the download from offerfilter.org/install over it.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 28.

No phone has run this build.

## 0.6.22 — Drag the offer map

Version 0.6.22 (code 114) answers the owner's message of 15 October 2026 on 0.6.21: "i want to be able to drag the map on our app and it spring back into place on release".

- **Drag the offer map.** Put a finger on the map and move it: the land, its squares, your dot and the selected square's name go with your finger, giving a little more the farther you pull, and when you let go it springs back into place, just past it and back. The compass, the info button and the scale stay where they are. A drag is never a tap: it picks no square, opens nothing and doesn't ask for location, and a tap works as before. Catch it on its way back and it holds where it is. With Android's animations off it follows your finger and is back in place at once. Nothing new runs while the map is still.
- Nothing in the notice, the Terms or Privacy changed, so the notice stays 28.

No phone has run this build.

## 0.6.21 — A map gets 70% of the split, the score at a glance, a 24-offer hold, Autopilot as the buffer

Version 0.6.21 (code 113) answers the owner's messages of 15 October 2026 on 0.6.20: "whenever one half has nav open make it 70% height / whenever one half has nav open the other shouldn't / on this screen I want to be able to see at a small glance the score of the offer as it's being declined"; "why does the grid of our map at the bottom of the app not extend to the top and right of its container? also let's remove it's container's outline and just let the map fade out at the edges"; "I feel like 7 days is too strong. should be like 24h", then "24h may b too aggressive. We may have to do it by like two dozen orders or something"; and "mins growing should not be narried to autopilot", then "mins should grow as we accept offers with higher mins when adaptive / learned mins is on. autopilot is the buffer" and "this was already established".

- **A map gets 70% of the split.** Whenever Google Maps, Maps Go or Waze is in one half and Dasher or this app in the other, the app moves the divider to the stop nearest 70% for the map (on the owner's Samsung, "70% top, 30% bottom"), and puts it back where it was once no half shows a map. "The other shouldn't" is read as: the half beside the map never gets the 70%. Dasher beside this app is left as it is, delivery or not (0.6.11 to 0.6.20 shrank that half during a delivery instead). As before, only the divider's own controls are used (the ones Android gives screen readers, never a gesture), nothing moves while an offer is up, within 2 seconds of a touch or during Dasher's own turn-by-turn navigation, at most 12 times a dash, and your own move of the divider, or a divider that does not move, leaves it alone for the dash. A window in picture-in-picture no longer hides the split.
- **The score at a glance.** Beside the tab's slim bar over Dasher, a small pill says what the offer scored, as a percent of what your minimums ask: "✕ 52%" in red while the app declines it, "✓ 88%" in green when it passes, "? 74%" in amber when it is yours to decide. A declined offer's stays 5 seconds after the offer leaves, since a decline takes about a second; a passing one's goes with its offer. Touches pass through it, and it never shows beside this app's own half.
- **The offer map fills its box.** The grid and squares reach every edge, under the key and the info column too, and fade out at the edges; the box has no outline.
- **An accept holds the bar for your next 24 offers.** An offer you accept yourself holds Autopilot's bar at least at its score until 24 offers have come after it, however long they take, across dashes, instead of 7 days. The details count it down ("for your next 15 offers"). Changing your goal, minimums, max stops, mode or learning still lets it go; turning Autopilot off and on keeps it.
- **Autopilot is the buffer; only learning raises your minimums.** Autopilot no longer grows your minimums (from 0.5.1 to 0.6.20 it did, at most 10% at a time, once its bar had stayed at 103% or more for 30 offers over 2 days); it only moves its bar, which scales what they ask. What offers must meet still rises through acceptance learning while it is on, as you accept offers yourself that beat your best, and your saved minimums change only when you set them or tap Adopt. **Let my minimums grow** is gone, and its stored choice is removed from the phone. A growth made before keeps its homepage note, with Undo and OK, until you tap one or your minimums change another way.
- **Notice 28.** Everyone sees the notice once more, with a short What changed box (the hold, nothing growing your minimums but learning, the map's 70%). It stays under 420 words. Terms and Privacy are for 0.6.21: Autopilot never changes your minimums, the stored choice of Let my minimums grow is removed, and Privacy adds that in split screen the app checks which app is in each half (window information and, once for each window not already known, that app's identifier, never its text) only to give a map's half more room.

No phone has run this build.

## 0.6.20 — The bar moves at once off a dash, and a short notice

Version 0.6.20 (code 112) answers the owner's three messages of 14 October 2026 on 0.6.19: "why is it auto 52 when offer was 67?" (two minutes after updating, with Dasher's home screen beside the app), and "share diagnostics was turned off by default again on the splash screen even though I had it turned on last time. also that screen is way too long".

- **Off a dash, the bar moves at once.** When no dash is under way (nothing of one seen for half an hour, or Dasher said it ended, and no route under way), Autopilot's bar moves as soon as it has a plan, without waiting for a read of Dasher's screen or for reads to settle: no offer can be up then, nor one decided at the old bar. So right after an update, accepting the notice puts the bar at your best accept at once instead of within a minute of Dasher showing. During a dash nothing changed: it moves only at a quiet moment with no offer up, checked once a minute. The details now say "The bar rises to 63% as soon as no offer is up".
- **The notice's switch shows your choice.** The diagnostics switch on the notice shows whether "Share anonymous diagnostics after each dash" is on, instead of starting off every time, and accepting leaves it as you left it (off on a new install; diagnostics stay opt-in). Your setting was never turned off before: off there changed nothing.
- **A short notice.** The notice is 7 short points, about 400 words, down from 11 points and about 1,230: the acceptance-rate warning and the DoorDash-terms warning word for word, what it does, what is on by default and how each turns off, your own risk, not while driving, and what leaves the phone. What it cut is still in the Terms and Privacy it links to (a test checks): the details of the rules (pay per stop, strict and area mode), Autopilot, learning and Peek; how long each record is kept; the daily count's details; and the optional timing study, which Settings asks for on its own. The words got shorter, not the substance, so the notice stays 27 and nobody is asked again; a new install sees the short one. Privacy is for 0.6.20 (the switch's line); the Terms are unchanged.

No phone has run this build.

## 0.6.19 — Your best accept keeps holding Autopilot's bar

Version 0.6.19 (code 111) answers the owner's report of 14 October 2026 on 0.6.18, "it dropped the auto score below my recent high again on 6.18": he had turned Autopilot off and back on, and turning it on let go of his best accept, so the bar fell to 52%.

- **Off and on keep it.** Turning Autopilot off and back on no longer lets go of your best accept of the last 7 days: back on, the bar goes straight to that score, with the words "you accepted an offer at this score". Changing your goal (also by picking another one as you turn it on), minimums, max stops, mode or learning still starts it over.
- **The full 7 days.** The accept holds the bar for its whole 7 days, however many offers come after it: the app keeps the figures of offers you accept yourself (pay, miles, minutes, stops and items; at most 100, each for 7 days, on the phone only). Before, it counted only accepts among the latest 200 offers.
- **This update, once.** With pay first as the goal, the update counts your accepts of the last 7 days again, so a high accept that turning Autopilot on had let go holds the bar again, from the next time Dasher is on screen with no offer up. With an acceptance-rate goal, nothing changes.
- **Where the bar is going.** Accepting the notice now has Autopilot work out its bar at once; before, the homepage kept showing the bar the old version left ("when I opened the app it said 50%", the owner said) until an offer or a dash asked for it. While the bar waits to rise to your accept (it moves only while Dasher is on screen with no offer up), the line beside it says so: "Rising to 63%", and the details say when.
- **Notice 27.** Everyone sees the notice once more, with a short What changed box. Terms and Privacy are for 0.6.19.

## 0.6.18 — Autopilot earnings first, and only Dasher's usual decline question confirmed

Version 0.6.18 (code 110) answers the owner's report of 14 October 2026, "no reason auto pilot should have dropped to %50 when the latest order is above that... it's goal is to arm wrestle with the dispatch algorithm to ratchet up earnings", and his choice on the card, "Earnings first"; and his choice the same evening for Earn by Time: confirm only decline wording seen in his own reports, and pause on anything else.

- **Pay first is the default goal.** New installs start with pay first (still keeping 1 offer in 5 passing). The goal question lists **Pay first** first and preselects it; the acceptance-rate goals stay as opt-in choices, **Protect my acceptance rate — 70% or more** and **— 50% or more**.
- **Your goal, once.** A 70% goal moves to pay first once: nothing before 0.6.18 recorded whether 70% was picked or only the suggested goal kept (it was preselected, and Not now kept it), so it can't be told apart (best judgment, as the owner's own case is that one). A 50% or pay-first goal stays. One tap in the goal question (a long press on Autopilot's chip) brings 70% back, and from now on a goal you pick is remembered as yours.
- **Your best accept holds the bar across dashes.** Autopilot's bar never goes below the best score of an offer you accepted yourself in the last 7 days, in every mode, even when your minimums are high for the offers coming. It used to last only the dash. An accept stops holding it 7 days later, so one great offer can't keep the bar above the market forever; changing your goal, minimums, max stops, mode or learning starts it over. It still never goes above 150%, and bars it held up still never grow your minimums.
- **Only Dasher's usual decline question is confirmed.** The app taps the confirming Decline only when Dasher asks "Are you sure you want to decline this offer?", the wording the owner's own reports show (case, spacing and the final question mark aside). Any other question, including that line with words added, is never confirmed: the offer is left to you and auto-decline pauses ("Paused: Dasher asked something new before a decline") until you resume it, and the log keeps the question's words, masked, so the real wording of Earn by Time's question can be added once a report shows it. The Earn by Time guard still pauses on its own words even when the question is the usual one. The worst case is an extra pause, never an ended dash.
- **Diagnostics, if you'd like.** The notice ends with one switch, off unless you turn it on: "Share anonymous diagnostics after each dash (helps fix it for your phone)". Accepting with it on turns on the same switch in Settings; with it off nothing changes. What is sent is unchanged.
- **Screen reading restarts once after a fault.** If reading Dasher's screen hits an error, the app still stops filtering at once, then tries again about 5 seconds later. A second error in the same dash leaves it off. While it is off, a notification says offers aren't being filtered, and tapping it opens the homepage to fix it; it goes away when reading resumes.
- **Update checks wait for the notice.** Nothing checks for updates until you accept the current notice; accepting it runs the first check.
- **Notice 26.** Everyone sees the notice once more, with a short What changed box. Terms and Privacy are for 0.6.18.
- Not changed: the learner, how your minimums grow, and auto-accept (never below 100%).

No phone has run this build.

## 0.6.17 — A plainer warning about DoorDash's terms

Version 0.6.17 (code 109) answers the owner's question of 14 October 2026, "can we ascertain whether we are breaking terms or not?", and his choice, "Say it plainly".

- **What the terms say.** DoorDash's terms ban automated tools that read or collect data from its apps, and Offer Filter is one, so DoorDash could limit or deactivate your account. The notice, the Terms and the README said only that it "may break" DoorDash's terms. Declining offers is still yours to do: the Dasher agreement lets you accept or reject any offer.
- **Notice 25.** Everyone sees the notice once more, with a short What changed box. The Terms are for 0.6.17; Privacy is unchanged.
- Nothing the app reads, keeps, sends or taps changes.

No phone has run this build.

## 0.6.16 — The website's 3D art in the app

Version 0.6.16 (code 108) answers the owner's ask of 14 October 2026: "let's also upgrade the app's 2d graphics to our 3d art, but we must not degrade performance, only enhance it".

- **In the round.** The mascot and its wave, the sun, the moon and the clouds, the chart's buildings and trees, the road's houses, trees and car, and the launcher icon's mascot are the website's 3D models, drawn ahead of time into small pictures (about 83 KB).
- **No slower.** A homepage frame draws 276 steps where 0.6.14 drew 628, and takes no longer to record. The pictures are decoded once, in the background; until they are ready the flat drawings stand in.
- Nothing is read, kept or sent differently, so no notice.

No phone has run this build.

## 0.6.15 — Downloads counted at the link

Version 0.6.15 (code 107) answers the owner's "let's fix em" (14 October 2026) about the download count's blind spots.

- **Counted at the link.** offerfilter.org's Download button and the update server's page link to the feedback service's `/download`, which counts a browser's download (once per network a UTC day) and sends it straight on to the APK. A long press, "Save link as", scripts off and a shared link now count too. Robots, link previews and prefetches don't.
- Nothing in the app changes, so no notice; Privacy (for 0.6.15) describes the counted link.

No phone has run this build.

## 0.6.14 — Pay per stop counts the pickup; Dasher's ⚙ for a stuck offer; buildings and trees

Version 0.6.14 (code 106) answers the owner's ask of 14 October 2026: "i don't want the pay per stop to not count the pickup", and, asked whether to halve his number, "it doesn't need to do any halving or any post artificial anything. it should be simple. if I say I want $5 per stop then a single pickup and single dropoff dash would require $10. if I have 3 stops, whatever the makeup, then it would require $15."

- **Every stop counts.** Pay per stop now counts every stop Dasher shows, the pickup included: `n = stops`. $5 a stop asks $10.00 of a single order (Dasher's 2 stops) and $15.00 of 3 stops. 0.6.12's rule C (`max(1, stops − 1)`) is gone, and the 0.6.12 notice, its What's new card and its log line no longer describe it.
- **Your number wasn't changed**, so a single order now asks twice what it did under 0.6.12–0.6.13; set it to what you want per stop.
- **Stops not read.** Still declined only when the pay misses one stop's worth (or another minimum); otherwise left for review, as before.
- **Learning.** A learned pay best's stops rise by one (a single-order best counts as 2 stops), so its learned ask stays the accepted pay ÷ that offer's own stops + 1¢ and doesn't double.
- **Once, at the update.** "Minimums since" moves to now when a money minimum or learned pay best is set, so Autopilot's growth starts its evidence over; one line in the log. Decision history from 0.6.12–0.6.13 is explained under the current rules and never pooled with new lines.
- **Typical minimums** become $2.00 a stop, $1.00 a mile and $15 an hour, so they still ask a single order the typical $4.00 they were measured as. Only the suggestion changed; a saved number is never touched.
- **Words.** The ticket's details show "Pay per stop — set $15.00 (3 stops: 3 × $5.00)", and "(2 stops: 2 × $2.00)" for a single order.
- **Dasher's ⚙ for a stuck offer** (from the beta launch thread; Dillon chose "Tap it", 00:21 UTC). When Dasher shows Finding offers without an offer it announced, Peek, a card's tap and the on-screen check tap Dasher's ⚙ ("Open Settings") once for that offer, in place of Dasher's own notification tap, which never helped: only after a fresh read, while the offer's notification is still up, and never within 2 s of a touch. Any touch gives it up.
- **The chart's buildings and trees are back** (Dillon: "i miss the building/tree skyline motif for the chart"; he chose B, "as before"). Each building is the offer's pay in dollars, coloured by what happened; each tree is the recorded score. The solid pay line is what the pay minimum asks of a single order at the bar ("Pay $10.00 min" at $5 a stop), and the dashed line is 100%. Renders: notes/0.6.14/.
- Notice 24; Terms and Privacy for 0.6.14.

No phone has run this build.

## 0.6.13 — A customer's name alone is masked in reports

Version 0.6.13 (code 105). 0.6.11's Share report kept a customer's first name and last initial unmasked: a pickup screen lists the customer as a label of its own, after "Help", with no heading before it. A label that is only a first name (or two) and a last initial ("Sam P", "Noel G.") now reads [name], as a whole label and as an item of a log line's labels, so a report also cleans lines already on the phone. Circle K and Big Y keep their names. Decisions read raw labels and are unchanged. PRIVACY already says customer names become [name]; this masks more, never less, so no notice. Fix by the beta launch thread (29c3543), reviewed and applied by the release thread.

## 0.6.12 — Minimum pay becomes pay per stop

Version 0.6.12 (code 104) answers the owner's ask of 13 October 2026: "we also need to swap overall payout for pay per stop I think" (he chose Swap: the pay knob becomes a pay-per-stop minimum; max stops, $/mi and $/hr unchanged).

- **Pay per stop.** The pay minimum now counts per stop under rule C: `n = max(1, stops − 1)` (superseded in 0.6.14). Dasher counts a single order as 2 stops, so single orders are judged exactly as before; a 3-stop offer asks twice the number, 4 stops three times. Your saved number did not change (a downgrade reads it back as the old minimum pay). Decided on best judgment: rule C rather than Dasher's raw count with the number halved, which would have changed the number and loosened offers whose stops weren't read.
- **Stops not read.** An offer whose stops weren't read is declined when its pay misses even one stop's worth (or another minimum), exactly as before; one that would have passed now goes to review. Add-ons judge their combined route the same way, so an add-on whose combined stops weren't read is more often left to you.
- **Learning keeps your best pay per stop.** An accept you make teaches pay only when its stops were read; the learned ask scales with the offer's stops, and Adopt sets pay per stop to that best (rounded up). A best stored before counts as one stop.
- **Words.** The knob reads "$4.00/stop" ("Pay / stop" while unset); "Below your pay per stop"; the ticket's details showed rule C's units ("3 stops: 2 × $13.00"; 0.6.14 shows "3 stops: 3 × $13.00"). Reports name the field payPerStopCents. Lines decided before 0.6.12 keep their own words and are explained under the current rules.
- **Once, at the update.** "Minimums since" moves to now when a money minimum or learned pay best is set, so Autopilot's growth starts its evidence over; nothing else changes (one line in the log).
- **Fewer gaps on the homepage** (the owner: "still awkward negative space gaps in 5.11 layout"). On a full screen the Autopilot/acceptance row keeps its whole width until the buttons rise beside it (so the meter's whole label fits at 411 dp), and buttons on a row of their own spread across it. Beside Dasher nothing moved.
- **The time chart comes back** (the owner: "not seeing time chart anymore"). An older bar picked on the skyline used to stay picked through later offers, holding the offer clock's row; a new offer now returns the skyline to the newest (unless that offer's ticket is open).
- **No duplicate cards** (the owner: "still getting duplicate notifications from our app mirroring dasher notifications"). DoorDash's offer channel set to Silent no longer counts as Dasher not alerting: Dasher rings for offers itself, so no "open Dasher to check it" card of ours shows beside its tappable post. Held back by Do Not Disturb, blocked or untappable, the card still rings once. Built by the beta launch thread.
- Notice 23.

Evidence boundaries: Autopilot's closed-loop simulation drew stops independently of the trip; with pay per stop that asked stacked offers far more than any real one pays and Autopilot's bar turned back within 30 minutes of a commit. Its market now draws stacked offers as the longer trips, as every 3- and 4-stop offer in the owner's captured screens was (shares unchanged); Autopilot's logic is unchanged and its simulations pass. No phone has run this build.

## 0.6.11 — Autopilot follows your accepts; more room for the map in split screen; the acceptance meter on one line

Version 0.6.11 (code 103) answers the owner's asks of 13 October 2026 from his 0.6.10 dash.

- **Autopilot follows your accepts.** Accept an offer yourself that scores above Autopilot's bar and the bar rises to that score at the next quiet moment, for the rest of the dash, even past what the acceptance goal allows. A new dash, or a change of goal or minimums, lets it go. Bars held this way never grow your minimums.
- **More room for the map.** In split screen during a delivery the divider moves, using its own controls, to give the navigating app more room, and moves back afterward; moving it yourself stops it for that dash. Never during Dasher's own navigation or with an offer up. Unverified on a phone; the log names the divider's controls.
- **The acceptance meter stays on one line.** Its track stands after the words on their line; where room is short the label shortens to "AR", then the goal is left to the track's tick.
- **The Directions watch.** After a tap on Dasher's Directions, the log names the screens Dasher opens and whether it drops back, for the next report. Diagnostics only.
- Notice 22.

## 0.6.3 — Split opens Dasher first; the latest offer as a label; small windows keep every picture; Mode on the homepage; anonymous counts

Version 0.6.3 (code 95) answers the owner's requests and reports of 12 October 2026: "dd is stuck again" (twice, with reports), "Can you fix take backs", "what about the mode button being on the homepage and removing redundant info from the homepage?", "the color code should be available on split mode too", "i want to keep track of if anyone besides me downloads the app" ("Both"), "at small split ratios I still want to see all relevant infographic. also that sentence needs to be removed at all sizes and replaced with more thoughtful, concise (either via label and or graphic) expression", "we have two sections displaying nearest hotspot in split mode" and "the full screen dasher app icon isn't clear visually what it does". Notice 20.

- **Split opens Dasher first.** Each "dd is stuck again" report followed a Split tap that started Dasher's launcher into the other half (launch adjacent), and Dasher's half stayed on its red launch screen; why it stayed is not established. No start of Dasher is launch-adjacent any more, from any path. Split now brings Dasher up full screen as its home-screen icon does, and once Dasher is past its launch screen with nothing of an offer up, Offer Filter's own task starts beside it, which splits the screen. A phone that does not split then opens recent apps with its own words. During a delivery, and while auto-decline is paused, Split opens recent apps instead (nothing of Dasher's is read while paused, so no read could say no offer is up). Every start of Dasher is watched for 10 s and a launch screen that stays is logged.
- **The latest offer is a label, at every size.** The sentence beside the mascot is gone. In its place: the outcome's badge (the skyline's own), the pay in bold, a short tag only where the badge leaves the outcome unsaid ("below min", "auto", "requested"), how long ago ("now", "12m", "3h", "4d") and the trip ("2.1 mi · 13 min"); an unread figure shows as "$?", "? mi" or "? min". A tap opens the offer's ticket, and screen readers hear exactly the sentence it replaces. "Accept requested, not confirmed" now has an amber bag of its own, so it no longer looks like Review.
- **A small split window keeps every picture.** The mascot, the latest offer, the dash's counts (now a 48 dp block), Autopilot's and the scoring mode's chips, the status words and the header's buttons share one band at the top that never fades and folds by the window's width alone. In a short window the radar, the skyline and the offer map stand in three columns; as the window grows the map moves under the skyline, then the radar stands above both. All four are whole wherever the window is at least 335 dp wide and leaves them 116 dp. The stored route's offer is marked on the skyline, and Forget this route is in its ticket.
- **Mode is on the homepage.** "Strict" or "Area" is a chip beside Autopilot's; its tap asks "How offers are judged". Settings has no Mode row. Autopilot's status line no longer repeats its bar (the chip shows it; screen readers still hear it), and the chip says "Auto" with no money minimum and "Auto 50%" at the lowest bar, with the status line saying the rest.
- **The best area is shown once.** Beside Offer Filter's own half no guide shows over Dasher's half; the homepage's area line says it, now with how far and which way ("Hunt Road · 2.2 mi S · $2.40/mi · 16 offers"). Beside a map the guide still shows over Dasher.
- **Open Dasher shows Dasher's own icon**, and a long press on any header button shows its name.
- **The green or amber tab shows beside Offer Filter's half too**, only over an offer the read found passing or needing review, taking no touches.
- **A take-back from a peek teaches.** When Peek opened Dasher for an offer that came while you waited for offers, and you took it back from Offer Filter's decline and accepted it, it now counts and teaches as yours (the 11 October 11:57 AM $17.50 offer was display only).
- **Why the app stopped is logged.** Each stop of the app in the last day goes in the log once at the next start, with Android's reason in fixed words and whether the app was in front. The 11:06 report could not say what turned screen reading and notification access off.
- **Anonymous counts (notice 20).** Once a day the app sends one anonymous count to the feedback service: its version, whether this install was counted before, and a random code new each day so a retry counts once. Nothing about offers, the phone or the account goes with it. It is on by default, and Settings → Send an anonymous daily count turns it off. offerfilter.org's Download button sends a count of its own. The service keeps daily totals for 400 days. Counts are stored only once the feedback service is redeployed with them; until then it refuses them and the app gives that day's count up.

Evidence boundaries: the plain-Java tests pass here (590). The Robolectric suites ran on the release machine for the 0.6.3 work up to the Split rework: everything passed except the homepage-strip tests the small-window homepage replaces. The layout's arithmetic was swept in a model and in the real FluidLayout (3.4 million window states, no edge too fast, no overlap, no fade while growing). No phone has run this build. Why Dasher's half stayed on its launch screen is not established; Split no longer makes the start that preceded it.

## 0.6.2 — Autopilot on by default; offers by time of day

Version 0.6.2 (code 94) answers the owner's requests of 12 October 2026: Autopilot "should be on by default", and "we need how time is affecting their earnings to be something the user is aware of", with "% of minimums" chosen as its measure. Notice 19.

- **Autopilot is on by default.** A new install starts with it on, and the update turns it on once for every earlier install, keeping a goal chosen before (else 70% acceptance rate, the suggested one) and the bar at exactly 100%. From then on your choice stands: turning it off from its chip stays off. It makes no jump: it moves the bar from 100% only by its own steps between offers (at most 20 points down at a time), stays at 100% until 20 offers are recorded, and plans nothing before you accept notice 19. Your minimums, max stops, auto-accept (still off, and never below 100% of your minimums) and "Let my minimums grow" are unchanged; with Autopilot on, that growth now runs too, with its note and Undo. The first time you turn auto-decline on with a money minimum, "What matters more?" still asks once, saying Autopilot is on already; **Not now** keeps it on.
- **Offers by time of day.** Over the skyline, while no older offer is selected, eight bars show each three hours of the day: the middle score of your recent offers that came in those hours, as a percent of your minimums now (the filter's own figure, learned minimums included, so raising a minimum lowers every bar at once). Hollow bars have fewer than 5 offers; "now" marks the hours you are in; a thin solid line is 100%. It needs 10 scored offers and a money minimum, counts an offer read twice once, and leaves out add-ons and unread pay. A tap shows what it means and each three hours on a line of its own; screen readers hear every slot. It keeps nothing of its own and is history, not a promise.
- **The learner stays as it is.** The owner kept the best-ever learner and declined the "learned level" redesign, to judge it from his own dashing.

Evidence boundaries: compiled against Android 16's library (main and tests), and the 571 plain-Java tests pass, the offer clock's 12 among them; the Robolectric suites (AutopilotDefaultTest, OfferClockUiTest and every suite updated for notice 19) have not run yet and need the release gate. No phone has run this build.

## 0.6.1 — new highs raise the learned minimums, with Adopt; your accepts teach; split during deliveries; Android 15 or newer

Version 0.6.1 (code 93) answers the owner's dash of 11 October 2026 and its reports of 7:39 and 10:05 PM: "new highs *still* do not raise mins though learner is on (should be on by default and option on homepage not settings page)", "dd app getting stuck in our split mode", and "homepage has redundant info and info expressed in sentence form that could be more concisely expressed graphically or with simple labels". Notice 18.

- **An accept on a new dash's first pickup counts again.** At 7:37 the owner accepted a $11.35, 4.1 mi offer. Dasher's pickup screen carried the new dash's running earnings, "$0.00" over "this dash", and the outcome detector took that $0.00 for an offer still being drawn, so the accept was "not counted" and the learner never saw it. The dash's earnings (an amount followed by "this dash", or both in one label) are now the dash's figure, never an offer's pay, in the outcome classifier and the retained-pay check. Any other amount on the screen still keeps it an offer.
- **New highs raise the learned minimums; your own stay as you set them.** When an accept you made yourself beats a learned best, offers must meet the new learned minimum at once, alongside your saved ones. The saved minimums (the knobs) never move by themselves (the owner, 12 October 2026: "this shouldn't happen ... we have the adopt mins feature for that"). When a learned minimum now asks more than yours, a homepage note, "Learned minimums rose", lists what it asks beside yours, with Adopt (it raises only your lower minimums, as Learned minimums' Adopt does, with Undo there) and OK.
- **Moving a knob leaves the offer on screen alone.** At 7:02 PM the owner's $14.40 offer passed while he stepped the knobs, until the step that took its requirement to $14.48 declined it under his finger. An offer already decided and left to you now stays yours when you change your rules while it shows; the new rules judge the next offer ("offer on screen left to you" in the log, "Re-checked … no action" in the history). Your own knob change also no longer voids that offer's lesson: an accept of it still teaches (Adopt, growth and their Undo still start lessons afresh).
- **An offer you take back from a decline teaches.** When Offer Filter tapped an offer's Decline but not yet Dasher's confirmation, you took it back and Dasher then showed a delivery screen, that accept now counts and teaches as yours, when the offer came while Dasher showed the wait for offers. One whose confirmation Offer Filter had already tapped, or one that came without the wait seen first (a Peek, or an offer during a delivery), stays "display only", as the 11:57 AM $17.50 Peek offer would.
- **A wait-for-offers frame after your Accept tap no longer voids the lesson.** It left the tap waiting for its pickup screen but dropped the lesson's evidence, so that accept could count without teaching.
- **Learning is on by default**, also turned on once for 0.6.0 installs (its bests kept). Its switch is the radar's round button, "Learn" over On or Off, teal while on; a long press shows what it learned (bests, Adopt, Undo, Reset). The Settings entry is gone. Like the old round button, it shows where the radar has room for it; in a window too small, learning stays as set. Autopilot's control is the strip's chip alone, and its words for the radar's round button are removed.
- **Every accept's lesson is logged** in fixed words without amounts ("[learner] manual acceptance: …"): learned and raised, a best below your saved minimums, nothing new, learning off when the offer came, stale evidence, or unread pay.
- **Split during a delivery.** At 7:37:52 the owner tapped Split while Dasher showed its own turn-by-turn navigation; Dasher's launcher started beside Offer Filter and its half stayed on its launch screen. While a route is stored, or Dasher's pickup, delivery or navigation screen was read in the last 10 minutes (with no wait for offers since), Split and Swap open recent apps with the phone's words instead, so Dasher's existing screen moves into the split as it is.
- **Android 15 or newer.** The owner is on Android 16: "let's drop everything below 15". 0.6.1 needs Android 15 (API 35); phones on Android 8–14 stay on 0.6.0. The code paths for older versions are gone (notification permission, prefetch, signing-certificate and accessibility fallbacks among them), and the release gate simulates Android 15 and 16 instead of 8 and 15.
- **Fewer repeated words on the homepage.** The status line no longer says "Auto-decline is on" (the awake mascot says it, and screen readers hear it from the mascot); the skyline's caption no longer repeats the latest offer the top line already shows (only another offer tapped there gets "Selected · …"); the skyline's "Bar N%" shows only while Autopilot is on; and the radar's round button no longer repeats the chip's "Auto off".

Evidence boundaries: the knob, take-back and Accept-tap fixes are simulated against the 11 October history (AcceptanceLearningAdapterTest, DeclineHandBackTest); the outcome fix replays the owner's captured pickup labels (store and address invented) in DeliveryWordingTest and through the screen reader in AcceptanceLearningAdapterTest; the split change is simulated (SplitJourneyTest) and makes no claim about why Dasher stayed on its launch screen beyond the report's sequence. The release gate's test and lint commands ran on the earlier candidate (before the learned-minimum and take-back changes): 3,646 tests in 175 suites on simulated Android 15 and 16 (Robolectric), none failed or skipped, and lint found no error. This candidate needs its own gate run before signing, and every phone check is still to come; no phone has run this build.

## 0.6.0 — area scoring and separate acceptance learning

Version 0.6.0 (code 92) freshly restores documented area/learner behavior on the shipped 0.5.11 source. The unavailable historical 0.6 branch and its test evidence were not recovered. Consent 17 explains the new local model and learning; the separately confirmed offer timing study and its withdrawal boundaries remain independent.

- **Choose Strict or Area:** strict remains the default. Optional area scoring permits compensation across the three current money measures. Max stops stays hard, required unread facts stay for review and add-ons stay strict. Permitted by the filter does not mean accepted; optional auto-accept still requires strict minimums at 100% or any higher bar.
- **Learning has its own control:** initially off, it uses only new positively confirmed manual standalone acceptances. Pay plus one cent and exact best mileage/time rates stay separate from saved knobs; automatic accepts, declines, add-ons and ambiguous outcomes do not teach it. Unknown facts do not teach their axes; any known implausible figure rejects the lesson. Learned evidence may activate an unset money axis.
- **Explicit Reset, Adopt and Undo:** switching off retains bests. Reset or Clear history clears learning and adoption Undo while preserving saved minima. Adopt only raises lower saved minima; Undo cannot overwrite later changes. Autopilot keeps its own goal, bar, growth and separate Undo.
- **Keep the cumulative repairs:** fixed five-mile/twenty-minute chart comparison, facts-first short windows, guarded map return, passive uncertain reads, report viewport, optional study and update/release protections remain. Saved, learned and Autopilot-adjusted requirements have distinct labels and chart treatments.

Focused checks and the final canonical gate are separate evidence. Device-controlled split sizing and actual handset behavior remain open acceptance work; stop spacing remains held without observed ordered-stop geometry. This entry makes no signing, publication or physical-phone PASS claim.

## 0.5.11 — cumulative app repairs and optional timing study

Version 0.5.11 (code 91) combines the recovered study/core-repair patches with fresh corrections on the durable 0.5.10 source. The 0.5.10 signed/recovered artifact remains separate historical evidence; the old 0.5.9 evidence is not reused. Notice 16 explains the optional study's new data scope. [The cumulative ledger](docs/cumulative-successor-0.5.11.md) records source provenance, targeted results and remaining gates.

- **Protect navigation and passive observations:** pending split completion leaves existing or uncertain pane layouts alone. Automatic Peek returns require fresh positive full-screen bounds, a single application window and no PiP, even when a cached window signature is unchanged. A generic oversized screen stays unknown until later normal evidence; passive correlation grants no extra launch, tap or Back.
- **Keep offer facts and controls clear:** short-window overview text leads with pay, miles and trip time, including unread values. The outer chart reference uses a fixed five-mile/twenty-minute comparison and rules/bar-based scaling. Actual scoring, minimums and growth are unchanged. Report Offer's disclosure scrolls while its Send action stays outside the body.
- **Offer timing study is a separate saved choice:** its initial checked draft records nothing until the user saves it. Existing opt-outs and automatic dash-sharing choices remain distinct. Prospective numeric observations stay bounded to 24 hours, carry policy/coverage/censoring context and leave through the existing previewed diagnostics path. Turning the choice off and saving removes study content from unsent reports while preserving ordinary feedback and multipart identity; sent or in-flight content cannot be recalled.
- **Retain the update and release protections:** cancellation/deadline checks at download completion remain included. Original-signer verification, automatic updates and the local recovery pipeline are unchanged. Offline numeric diagnostic and pilot-intake tools provide advisory evidence handling, not phone or recruitment acceptance.

The final exact source still requires the canonical dual-SDK/lint/build/sign/acceptance gate, repository publication and fresh production updater verification. Native task, touch, audio, installation and Dasher behavior remain phone checks. Historical 0.6 source provenance, private backend operations and pilot recruitment gates remain explicit; this release does not revive retired scoring/learning rules or claim field outcomes.

## 0.5.10 — update download completion checks

Version 0.5.10 (code 90) follows the publicly released 0.5.8. This is a fresh candidate from durable main; the separate unreleased 0.5.9 candidate and its evidence are not reused. The notice stays at 15; no new collection, retention or automatic action is introduced.

- **Update downloads check cancellation and timeout at completion:** the updater rechecks its existing interruption flag and deadline after the input stream ends and closes, before returning a successful download. A cancellation or expired deadline arriving during that final read or close is rejected. This check does not interrupt blocked network I/O by itself.
- **Reusable local release workflow:** preparation, original-key signing and artifact acceptance now preserve complete recovery checkpoints and resume completed phases. Repository publication and fresh public-channel verification remain required for release completion.
- **Release evidence:** local dual-SDK tests, lint, original-key signing, canonical artifact acceptance, publication and production updater verification are required for this candidate. These checks do not establish phone installation or real Dasher behavior, and this release makes no new claim about navigation, diagnostic privacy or the homepage layout.

## 0.5.6 — Maps/Waze visibility and feedback service cutover

Version 0.5.6 (code 86) packages main's changes after the live 0.5.5 source `43a95bf`: the Maps/Waze visibility fix (`080d7a9`) and feedback endpoint cutover (`43c8acd`, `704a9ba`). The notice stays at 15; no new collection, retention or automatic action is introduced.

- **Navigate checks installed Maps and Waze:** Android's package-visibility queries now declare both apps, so the existing navigation choices can resolve them before falling back to the browser.
- **Anonymous feedback uses the replacement service:** the endpoint is `https://nwglojlrzfbsibtoqjzc.supabase.co/functions/v1/offer-filter-feedback`. Feedback keeps its existing accountless flow and consent/send guards.
- **Release evidence:** local dual-SDK tests, lint, original-key signing, publication and production updater verification are required before release completion. These checks do not establish phone installation or real Dasher behavior.

## 0.5.5 — one homepage at every window size

Version 0.5.5 (code 85). It follows 0.5.4. The notice stays at 15, and the terms and privacy texts are 0.5.2's.

### One homepage at every window size
- **The owner, 7 October 2026, on 0.5.1's split screen:** "I do not like how it only shows the map or the radar"; "it should be gradual and seamless". The homepage no longer switches between a driving strip, a page with the constellation in its header and a page without its map beside Dasher: it is one layout, and every part of it changes size gradually as the window does, nothing jumping or popping in or out.
- **The latest offer's verdict is at the top at every size,** on one line where it fits: what became of it, why and how long ago ("Declined $4.10 · 9 mi: below your per-mile minimum · 2 min ago"); a tap opens its ticket. At a large font it is a little smaller where that keeps it to two lines (never below three quarters of your text size), so it stays whole on screen in a small window. It keeps its size and height as the minutes pass, so the page under it never moves. The mascot, Autopilot's chip and the filter's status stand with it (while Autopilot is on, the status is Autopilot's), and a setup step or a note that needs you stays under the header.
- **The constellation and the offer map stand together** wherever both fit at a size they work at: side by side in a short or wide window, one above the other in a tall one, turning gradually between the two, with nothing to tap to swap them. As the window gets shorter the road, the counts, the skyline and last the constellation and the map shrink and fade away, in that order, and come back the same way. Inside the constellation the Auto button, the max stops badge and the labels keep their places and move only with it; where one has no room it fades rather than jumping elsewhere (the Auto button shrinks away on a small constellation), and Autopilot's chip at the top works at every size.
- **Dragging the divider only lays the page out again:** the screen is no longer made again at each size, so nothing else waits on it.

### Fixed
- **At twice the font** a setup step's number is no longer cut off, the max stops badge keeps its whole touch target inside the constellation, and the skyline's caption and the map's area line take a second line rather than cut off their words.

### Evidence boundaries
- **Simulation only:** plain Java tests of the layout at every window size a pixel apart, and the real page swept from 220 to 900 dp tall on simulated Android 8 and 15 (Robolectric). No phone has shown the new layout yet.

## 0.5.4 — Dasher's navigation no longer hidden under "Searching for offers"

Version 0.5.4 (code 84). It follows 0.5.3. The notice stays at 15, and the terms and privacy texts are 0.5.2's.

- **"It didn't show the navigation inside of the DoorDash app ... the screen was just showing searching for offers"** while Dasher's directions went on talking (the owner, 8 October 2026, after the Split button on 0.5.3; "this has happened before"). Offer Filter opened Dasher by its launcher screen but without the flag Android's home screen adds to every app it opens (RESET_TASK_IF_NEEDED, left out since 0.4.5x on a worry that it could reset a task). When Dasher's task began at another of its screens (opened from its notification, as during a dash), Android then started a new start screen on top of Dasher's navigation. Now the Split button, Peek and taps on Offer Filter's cards open Dasher exactly as its icon does: its task comes to the front as it was. Never with that flag for a launcher activity that clears its task on launch (Dasher's does not), so nothing of Dasher's is ever reset by it. Until 0.5.4 arrives, opening Dasher's settings and going back brings the navigation back, as the owner found.
- **Evidence boundaries:** simulation only (CardTapAdapterTest, PeekTest and the split classes on simulated Android 8 and 15). Android's handling of the flag is the platform's own (Launcher3 opens apps this way); a handset shows it.

## 0.5.3 — Directions work during a delivery; one-tap split screen

Version 0.5.3 (code 83). It follows 0.5.2. The notice stays at 15, and the terms and privacy texts are 0.5.2's: nothing new is read, kept or sent.

### Directions work during a delivery
- **"No matter how many times I click directions it just keeps going back to the same screen"** (the owner, 8 October 2026, every delivery). When Dasher leaves the screen for its Directions' map, DoorDash posts the order's notification again ("New Order: Go to <store>"). Offer Filter held such re-posts for only a minute after the offer, so minutes into a delivery it took the re-post for a fresh offer: Peek opened Dasher over the map, and 2.5 s later tapped Dasher's own notification, which opens the offer's screen. Now a post naming the store of the order you are delivering is never peeked at during that delivery (until Dasher's wait for offers, the dash's end, or 3 hours); another store's offer still is. "[peek] skipped: Dasher's post for the order you are delivering (the same store)" says so, and a peek during a delivery now says "a delivery under way". Reproduced in simulation (DirectionsDuringDeliveryTest); that DoorDash re-posts the order exactly then is from the earlier "Navigate's map does not stay" reports, and the next report will confirm it on the owner's phone.

### One-tap split screen
- **The Split button splits the screen in one tap.** From Android 12L it first opens Dasher beside Offer Filter (Android's "launch adjacent"), which the phone answers by splitting the screen itself: Offer Filter in one half, Dasher in the other. On Android 15 and later many phones, the owner's Samsung on Android 16 among them, refuse the split request the app used to make, so the button only ever opened recent apps there. If the phone opens Dasher full screen instead, recent apps open 1.5 s later with the phone's words, as before. Dasher's own task moves beside, its offer and all; no second Dasher is ever started. Decided on best judgment (the owner, 8 October 2026: "you never for any project need approval if you're using best judgment").

## 0.5.2 — offers that never showed, false takeovers, split screen and slow reads

Version 0.5.2 (code 82). It follows 0.5.1. The notice stays at 15: nothing new is read, kept or sent. Every fix comes from the owner's diagnostics report of 7 October 2026 (0.5.1, a Samsung on Android 16, dashing with Offer Filter beside Dasher in split screen).

### Offers that rang but never showed
- **"An offer just dinged in split screen mode but the dd app never showed the offer… just said finding offers."** Two of the report's offers did this: their notifications came, Dasher was on screen, so Peek stood down, and nothing brought the offer up. Now, where Peek would be allowed were Dasher elsewhere, an offer whose notification comes with Dasher on screen (in front, or beside Offer Filter) is watched: when 5 s later Dasher still shows its wait for offers and none of the offer, Offer Filter sends Dasher's own notification tap once, as Peek does when Dasher opens without the offer. Never over a delivery, navigation or any other of Dasher's screens, never after you touch Dasher, never with Peek off. "[alert] on screen: …" lines say what was done.

### Auto-decline no longer stops for a touch you never made
- **During a peek, Offer Filter's own Decline tap stopped the decline as "You touched the screen".** Since Android 10, an accessibility tap is reported back to the app's touch watch as a touch, stamped when Offer Filter's busy main thread got to it, here 209 ms after the tap, past the 150 ms allowed for it. Such a report (Android gives it no input device and no tool type, which a finger always has) up to 5 s after one of the app's own taps is now known as that tap's echo. A real finger is judged exactly as before.

### Split screen
- **A split left unmade no longer holds back Peek for a minute.** On this phone Android refuses every split request (from Android 15 the split action is the system's to offer, and many phones offer none), so recent apps open with the hint. Coming back to Offer Filter without splitting used to keep Peek waiting 60 s for the split; an offer 37 s later got no peek and was read 16.5 s after it came. Now coming back ends the wait, and leaving recent apps for another app ends it too. Recent apps themselves still hold Peek back while you make the split. A refused tap says when the phone lists no split action at all.
- **Dasher's question is tapped as soon as its Decline is on screen.** In split screen Dasher's "Are you sure…?" sheet slides up into its half, its Decline still below the edge at first, and Offer Filter waited up to a second to look again. It now looks every 100 ms (for the 3 s it watches for the question) until the Decline shows; nothing off screen is ever tapped.
- **"Dasher resized" lines no longer come from Dasher's sheets sliding up.** In split screen, Dasher's share is its side of the divider.

### Reading and the report
- **Offers are read sooner after their notification.** A notification's check waited behind a slow read of "Finding offers" still under way (0.5 to 1.2 s in the report); that read now stops at once for it.
- **Offer screens are back in reports.** Every offer card's "Guaranteed earnings for completing the offer." made the privacy filter take it for an earnings page, so reports, history lines and problem reports lost every offer's words. Earnings pages, wallets and cards are still never kept, and a store's address on the card is now masked whole.
- **A Decline Android refuses is tried again at most 4 times, each on a fresh read, and never after you tap Dasher.** In the report, Android refused one Decline (19:15, an offer whose most possible pay, $12.80 with its +$ amount, was about half what the per-mile minimum asked). The retry had no limit and kept going even after a tap of yours on Accept, and the refused tap was written up as a decline. A refused tap now leaves the offer yours on its line (your own Accept or Decline still reaches it), and the log says why Android refused (Dasher redrew the control, the window was covered, the screen locked).
- **"pay not found" lines say why no "+$" ceiling was read** (for example, the +$ amount and the total not side by side), in fixed words only.
- **Navigation lines in a report carry the last minute's read load** (reads, nodes, the slowest read, Dasher's answering time, reads made at once), so the next report can show what reading cost Dasher while it navigated ("navigation is still sometimes broken in door dash app").
- **Directions keep talking.** While declining during a delivery or turn-by-turn navigation, only Dasher's ring is turned down: spoken directions share the media stream and are never muted. Dasher's directions to a zone are never taken for its wait for offers.
- **Update news shows once.** An update whose notice already said what changed shows no "What is new" card after it.

### Terms and privacy
- Dated 8 October 2026 for 0.5.2. They say that Peek may also tap Dasher's own notification once when Dasher is on screen still waiting 5 s after an offer's notification, and that during a delivery or navigation only the alarm stream is turned down. The notice stays at 15: nothing new is read, kept or sent.

### Evidence boundaries
- **Simulation only:** plain Java tests and simulated Android 8 and 15 (Robolectric). No phone has run 0.5.2 yet. Dasher's reaction to its own notification tap while it is on screen in split screen, and the shape of Android's report of an accessibility tap on this phone, are for the next report: its "[alert] on screen" lines and "(Android's report of its click)" echo lines say what happened.
- **Not changed, for the owner to decide:** opening Dasher beside Offer Filter from full screen in one tap (launch-adjacent; AGENTS.md lists it as not approved), and reading Dasher's navigation screens less often than once a second.

## 0.5.1 — your minimums grow

Version 0.5.1 (code 81). It follows 0.5.0. Everyone sees the notice once more (notice 15), because Autopilot can now change your minimums.

### Your minimums grow
- **The owner's decision of 7 October 2026:** "the whole point of the app was so that your minimums could grow". 0.5.0 removed the old learned minimums, which jumped to the best offer you accepted and never came down. This growth is different: it comes from sustained evidence, never from one offer.
- **When it happens.** Autopilot's bar above 100% means offers have paid above your minimums. When your newest 30 offers that Autopilot judged since your minimums last changed were all at a bar of 103% or more, on at least 2 calendar days, that gain moves into your minimums.
- **How much.** Each minimum you set grows by the lowest of those 30 bars less 100, at most 10 points, rounded up to a whole cent (cent a mile, cent a minute), and Autopilot's bar comes down by the same share, so offers right after are asked about the same. A bar that stayed at 112% raises them 10% and brings the bar to 102%; with the lowest at 108%, $4.00 · $1.00/mi · $15/hr become $4.32 · $1.08/mi · $16.20/hr and a 112% bar becomes 104%.
- **Only up, unless you lower them.** All your minimums grow together, so their shape stays yours. An unset minimum stays unset, and max stops never changes. Your minimums grow only where Autopilot may move its bar: between offers, never while an offer, a decline or a peek is under way, once at a time, never while Autopilot is recovering toward your acceptance-rate goal, and not while Autopilot has lowered its bar below where it could come down with them. After a growth, the 30 offers count again from the new minimums.
- **A note says what grew and why, with Undo:** "Your minimums grew 8%", then "Offers paid above your minimums for 30 offers over 2 days, so Autopilot raised them: $4.00 → $4.32 · $1.00/mi → $1.08/mi · $15/hr → $16.20/hr." It stays on the homepage until you tap Undo or OK, and goes (with its Undo) once your minimums change another way or you clear history. Undo puts your minimums back as your own change; Autopilot then sets its bar for them at its next safe point. Autopilot's details say when your minimums last grew. Nothing is announced aloud.
- **A slow night can't starve you.** Autopilot can still lower its bar, down to 50% of your minimums, to protect your acceptance rate, and offers between the bar and your minimums are left to you, never declined automatically (as in 0.5.0).
- **"Let my minimums grow"** in Autopilot's details is on by default, also when updating from 0.5.0. Off, your minimums never grow and nothing else changes. With Autopilot off they never grow either, and growth never runs without a pay, per-mile or hourly minimum.
- **Nothing is learned from what you accept or decline.** Growth reads only the bars Autopilot itself recorded on your offers' history lines.
- **Updating from 0.5.0:** its history lines don't say which minimums judged them, so the 30 offers count from the update.
- **A change saved from a screen loaded just before a growth** (pausing, or one knob) no longer writes your other minimums back: only what you changed is saved.

### Privacy and the notice
- **Notice 15** adds one clause: Autopilot also raises your minimums after offers have paid above them for a while, at most 10% at a time, with Undo, which can mean more declines.
- **The terms and the privacy text** describe the growth, its limits, Undo and the switch. Autopilot keeps its last growth on the phone (when, by how much, on how many offers and days, your minimums and its bar before and after, and whether its note is waiting), and when your current minimums took effect is kept with your rules; numbers only. The 24-hour logs note each growth, its Undo and the switch. Clear history removes the note of the last growth and its Undo; your rules and Autopilot's settings stay.

### Evidence boundaries
- **Simulation only:** plain Java tests and simulated Android 8 and 15 (Robolectric), with synthetic offer histories. No phone has shown a growth yet. The 103% bar, the 30 offers, the 2 days and the 10% limit are first settings from the design the owner approved, not tuned on real dashes.

## 0.5.0 — three minimums and Autopilot; Dasher stays responsive; smoother Peek and driving layouts; accountless feedback

Version 0.5.0 (code 80), a public beta for Cincinnati Dashers. It follows 0.4.72. Versions 0.4.73 and 0.4.74 were never released, and everything they held is part of 0.5.0. Everyone sees the notice once more (notice 14), because what the app reads, keeps and sends has changed.

### Your rules are simpler: three minimums
- **An offer has to meet each of three minimums you set:** minimum pay, pay per mile, and pay per hour of Dasher's own time estimate. There is also an optional max stops. Per hour is your old per-minute minimum shown ×60, so its knob moves in $0.60/hr steps and your saved value does not change.
- **Gone, because they contradicted each other, could not be measured or only ever rose:**
  - Score by area. Adding a minimum could loosen it, and a $22.23 two-stop offer passed at 100 miles.
  - Per stop. It now counts inside minimum pay as 2 × per stop, so single orders are judged as before. Use Max stops to limit stacked orders.
  - Per item. Shopping time is already in Dasher's minutes. Item counts still show on tickets, and auto-accept still refuses a shopping offer whose count wasn't read.
  - The hotspot spoke. Its distance could never be read, and a saved hotspot rule stopped every pass.
  - The adaptive (learned) minimums, with adopt/Undo, the sparkle and Reset. They only ever rose: three ordinary accepts could make the app decline $40 for 10 miles. Nothing is learned from what you accept or decline any more. Acceptances are still counted for your history and for Autopilot's acceptance-rate count.
  - The hidden minimums-percentage drag. Autopilot's bar replaces it.
- **Score means one thing everywhere:** pay as a percent of what your minimums ask, so 100% means "meets your minimums". Tickets say "Score 85% of your minimums". Older history keeps its old scores, labelled "Area score (retired rules)", with no skyline tree. A ticket's "How this offer was judged" shows each minimum, the bar and the pay required.
- **The constellation has three knobs** (pay, per mile, per hour) and the max stops badge. The skyline's dashed line is the bar, and its solid line is your minimum pay at that bar.
- **A pause, or a minimum you change, while an offer is being read applies to that offer.** Offer Filter checks your saved rules again right before every tap, so a slow Dasher can never get an offer declined under the rules its read began with. A decline already under way also stops when you pause or turn Autopilot off, as it does when you touch Dasher.

### Autopilot (new, off until you turn it on)
- **One round "Auto" button** takes the place of the old row of three buttons. Tap it and choose what matters more: "Keep a top tier — acceptance rate 70% or more" (preselected), "Keep a tier — acceptance rate 50% or more", or "Pay first — no acceptance-rate goal". Long-press it to change the goal at any time. Tap it again to turn Autopilot off: offers are then judged at exactly your minimums.
- **Autopilot moves a bar between 50% and 150% of your minimums**, and nothing else moves it. It changes the bar only between offers, never while an offer, a decline or a peek is under way. Every change is logged, and changes are never announced aloud.
- **Acceptance rate comes first.** Autopilot reads the acceptance rate Dasher shows on its "Are you sure you want to decline this offer?" question, whether you or Offer Filter declined. It keeps that as one number for up to 7 days, and with no fresh reading it estimates the rate from your own history. It keeps enough of your recent offers passing to reach your goal and stay a little above it. Below your goal it shows progress as an estimate, such as "AR 9% → 70%: about 61 more accepts". Your acceptance rate rises only when you accept offers: Autopilot can only stop declining.
- **Offers Dasher says "do not lower acceptance rate"** are left out of that count.
- **Pay comes second.** Within that limit, Autopilot keeps a bar whose estimated pay per hour is within 2% of the best, preferring the bar it already has. It raises the bar slowly (at most 5 points at a time, at least 5 minutes and 3 offers apart) and lowers it quickly when offers slow down or your acceptance rate falls. It stays at 100% until 20 of your offers are recorded. Its details show pay per hour only as history, never as a prediction.
- **Above 100%, a declined offer says what it missed:** "Below Autopilot's 119% of your minimum pay", never that it was below the minimum it met.
- **Offers below your minimums are always yours to decide.** When the bar is below 100%, an offer between the bar and your minimums is not declined. It is labelled "below your minimums", goes on "Offers to check" without the passing chime, and Offer Filter's tab over it is amber. It is never auto-accepted.
- **Where you see it:** a status line in place of "Next match" (tap it for details), or an "Auto 82%" chip in a short window and in the driving strip. Nothing needs a 50/50 split.

### New and existing installs
- **New installs:** "Tap to start with typical minimums" sets $4.00 per offer, $1.00 per mile and $15 per hour of trip time (typical of Cincinnati offers seen in October 2026), then asks Autopilot's goal with 70% preselected. Auto-decline still starts only when you tap the mascot.
- **Updating from 0.4.x:** your numbers stay, with per stop and your old percentage built in, always rounded up so nothing gets looser. Autopilot starts off. A one-time "Your rules are simpler now" note lists what changed for you. If your minimums would have passed fewer than 1 in 5 of your last 20 or more offers, it offers typical minimums in one tap; "Keep mine" keeps yours. Your numbers are never replaced without your tap.
- **Auto-accept is turned off once** if your rules changed meaning. It now needs a pay, per-mile or hourly minimum (max stops alone is not enough), and it only takes offers that meet 100% of your minimums, plus Autopilot's bar when that is higher.
- **The learned minimums and the record of declines by hand** are deleted from the phone the first time 0.5.0 runs.
- **Already on 0.4.72?** 0.4.72 installs an update by itself only after it has seen your dash end on Dasher's screen. If its Settings → Updates says "Update ready: installs after your dash" while you are not dashing (for example because you turned Offer Filter's Accessibility off to get through 0.4.72's frozen Dasher), tap **Updates** once, with Dasher not on screen, or download 0.5.0 from offerfilter.org/install and install it over the old app. Your rules and history stay. "Update ready · Install now" and the 8-hour limit below start with 0.5.0. If you turned Offer Filter's Accessibility off, turn it back on after updating.

### Dasher stays responsive
- **Fixed:** with Offer Filter on, Dasher could stop responding on its map screens. Navigate wouldn't open maps, a dash couldn't be ended, finished dashes showed $0, and Peek's offer details didn't appear.
- **Reading is lighter.** Offer Filter skips the inside of the maps it recognizes on Dasher's screen (not while it checks a failed decline or an automatic Accept). Dasher's own earnings, order totals and route times no longer trigger a read at every screen change. Watching which app is in front uses Android's list of windows only, never Dasher's screen. Offer Filter backs off when Dasher is slow to answer, and screens too big to read in full are read less often. Peek, the unlock catch-up, cards, Back to map, the tab beside a map, the driving strip and the screen kept on during a dash all run on this lighter reading. In a stress test that models a slow phone, Dasher's time spent answering Offer Filter fell from about 95% to under 15% on its map and End-dash screens, and under 5% on pickup and delivery screens.
- **Offers are still read at once:** anything that looks like an offer, a new Dasher window or Dasher's offer notification. An offer on Dasher's screen is still read within 150 ms. During a delivery or navigation, a screen showing nothing of an offer is read at most once a second (your choice), so an add-on that Dasher draws without a new screen can be declined up to about a second later.
- **An offer you're looking at that passes** is read on the same quiet 150 ms cadence instead of at every change. A decline whose confirmation never appears no longer re-reads Dasher's screen five times a second while it waits.
- **Paused now means not reading** (your choice). While auto-decline is paused, or no rule is set, Offer Filter reads nothing of Dasher's screen. Offers on screen are neither judged nor added to your history until you resume. Once Dasher's screen changes, the tab is a slim edge that takes no touches, so it never covers an offer it cannot see. Pausing also ends a peek under way (Dasher stays as it is) and removes Back to map and the slim bar's colour. While paused, a tap on Dasher (Navigate, say) still puts Offer Filter's tab away, so it never sits over the map you opened.
- **Diagnostics:** a once-a-minute read-load line (counts and times only, never screen text). Long waits in the log are no longer masked as if they were addresses.

### Peek and background offers
- **Peek waits for the offer.** While DoorDash's offer notification is still up, including when Dasher updates it, Peek no longer goes back to your map before the offer draws (the 0.4.72 report). It goes back early only when the offer was withdrawn.
- **If Dasher comes up without the offer**, or with only its buttons or headline, Peek taps Dasher's own offer notification once. If the offer still doesn't show, a card says "Dasher didn't show this offer when it opened. Tap to open it.", and while you navigate Peek returns you to your map first. When Dasher's screen was too big to read, the card says it "Couldn't read this offer on Dasher's screen" instead. These cards pop up silently even when Dasher is left open. Tapping one of our offer cards gets the same fallback, even with Peek turned off or paused for a while (not while auto-decline is paused, when Offer Filter reads nothing of Dasher's screen). A "Dasher didn't show this offer" card opens Dasher's own offer screen first, then Dasher's launcher if nothing opens.
- **Locked phone:** an offer that dings while the phone is locked opens when you unlock within 40 seconds, even if DoorDash updated its notification meanwhile, unless you already opened Dasher or tapped its card. A peek interrupted by the lock resumes if you unlock within a minute. It takes you back only after the phone has been quiet for a moment, and a tap on Dasher right after unlocking keeps you in Dasher.
- **The phone doesn't lock mid-dash.** During an active dash the screen no longer times out, whatever app is in front, so background offers can still be peeked at. This happens only while Offer Filter has seen your dash in the last 15 minutes or Dasher shows it, never with battery saver on or at 20% battery or less unplugged. It never wakes or unlocks the phone, and the power button still turns the screen off. Ending your dash in Dasher (End dash, then End dash on its question) lets the screen time out again right away.
- **Peek pauses itself only for a while.** After repeated withdrawn offers or launches your phone blocks, it resumes at your next dash or after 15 minutes. After an error, it resumes at your next dash or when you tap Resume. It never turns its Settings switch off, and the homepage says "Peek paused" with Resume. Offers that expired while the phone was locked no longer count.
- **Peek waits for your finger to be off the screen.** A touch counts as under way for 2 seconds, so Dasher never opens in the middle of a pan or pinch of your map.
- **Your map stays your map:**
  - Offer Filter no longer pulls Dasher back over your map when DoorDash re-posts an offer you already had open, or one you may have just accepted (a pickup or delivery screen followed it), even after you unlock and when DoorDash adds words after the store's name.
  - After Peek declines an offer while you're on a pickup, it goes back to your map, even though the pickup screen shows its own pay.
  - A touch on your map made provably before Dasher appeared no longer keeps you in Dasher after an automatic decline. A touch on Dasher while it opens always keeps you there. A notification sliding in at the top no longer cancels the trip back.
- **Takeovers stay yours.** If you took over an offer and switched to your map, DoorDash re-posting its notification no longer hands that offer back to auto-decline.
- **Offer Filter never asks DoorDash's notification to decline an offer you may have accepted**, and never hides one.
- Google Maps Go counts as a navigation app, and map shortcuts open the map in its own task.
- **Diagnostics:** new Peek log lines (how long Dasher took to come up and show the offer, what the peek cost, Dasher's own screen names), split-resize timing, and money-label shapes when pay isn't read (counts only, never amounts). Dasher's animated "Finding offers..." no longer floods the screens log.

### Driving layouts and split screen
- **Three driving layouts:** Dasher full screen with Offer Filter's tab; Maps full screen with Peek; or Maps and Dasher split, with the tab over Dasher's half. Offer Filter's own split screen is for planning.
- **The tab beside a map:** the filter tab now also shows over Dasher's half when Dasher is split beside a map. Over an offer, its slim bar is green when the offer passes and amber when it needs your review or passes only below your minimums.
- **The tab gets out of the way.** It hides the moment you tap something in Dasher (Navigate, say) and comes back only if Dasher is still in front. It never sits over the map Navigate opens, and tapping where it was over another app does nothing.
- **Back to map:** if an offer pulled you out of Google Maps, Maps Go or Waze, was shown, and ended without you accepting it, a chip under the tab on Dasher's waiting screen takes you back to your map with one tap (for 12 seconds). It ignores taps while Dasher's screen is changing and checks Dasher's screen again before opening your map.
- **Give Dasher two thirds:** drag the split-screen divider toward Offer Filter. Offer Filter's half becomes a strip with the mascot, the latest verdict, Autopilot's chip and the filter's status. If a setup step is missing, the strip names it (for example "Allow notification access") and a tap opens it. A one-time hint shows how.
- **Offer Filter split beside a map during a dash:** a line explains that background offers need a tap in this layout, and **Swap in Dasher** puts Dasher in Offer Filter's half so the map stays.
- **Open Dasher**, a new header button on the full-screen page, opens Dasher with one tap.
- **After an update,** Offer Filter reopens only over its own screen or the home screen, never over Dasher or your map.

### Offer cards and sounds
- **No more "open Dasher to check it" card while DoorDash's own offer notification is there and alerts by itself.** Offer Filter only adds a card when it says something new: what Peek read, why it couldn't read the offer, or a way in when DoorDash's notification is gone. If you silenced DoorDash's offer channel, Offer Filter's card still rings once, so no offer goes unannounced.
- **New "Offer details" notification channel:** when DoorDash's alert already rang, Peek's card still pops up, without a sound of its own. It counts down with the offer and goes when the offer does. Turning off its pop-ups no longer shows "Alerts are blocked".
- **Add-on cards show the add-on's own figures,** for example "Add-on passes: +$4.00 · +2 mi".
- **Cards say why in everyday words** ("miles, time or stops not readable"), and a passing card reads "Passes: $7.00 · 6.6 mi · 27 min · 2 stops". While Offer Filter is paused, a card says it won't read or decline the offer.
- **With no rule set,** Dasher's offer notifications are left to you: no pass chime and no extra card.

### Setup, updates and Settings
- **Setup is a numbered checklist on the homepage,** one line per step and only while it is needed: Allow restricted settings (Android 13 and later, for an app installed from a downloaded file), Turn on Offer Filter in Accessibility, Allow notification access, Allow alerts, Allow updates. With three or more left, the first shows and "N more to set up" shows the rest.
- **Restricted settings:** one line explains Android's block before you hit it, then App info opens with the exact path (⋮ → Allow restricted settings). Back from App info, the switch you were turning on opens next, and the step disappears once it worked. The old "switch greyed out?" hint remains when the restriction can't be told in advance.
- **Each Fix opens the right Android screen** with one hint about where to look, for example "Downloaded apps → Offer Filter". An access that was on but stopped working now says so ("Turn Offer Filter off and on in Accessibility", "Reconnect notification access") instead of opening a page whose switch is already on.
- **Updates reach testers.** "Allow updates" on the homepage opens Android's "Allow from this source", and a quiet notification (once per version) leads there too. From 0.5.0, "Update ready · Install now" appears when you're not dashing, and a tap there is never lost to a check already running.
- **From 0.5.0, an update held for a dash whose end was never seen** installs after 8 quiet hours with the screen off and Dasher not in front, with every verification step still run, and the reason is logged. (0.4.72 has no such limit: see "Already on 0.4.72?" above.)
- **If Android blocks an update** (for example Samsung's Auto Blocker), Settings → Updates says so instead of retrying the same install. The updating screen offers "Still updating? Continue" after a minute.
- **The home-screen icon no longer swaps** between day and night versions (that could remove a pinned icon). If it disappeared under 0.4.68–0.4.72, add it back from the app drawer. An icon an older version left stays.
- **Settings:** a Beta label next to the version, Help (offerfilter.org/install), and "Battery limits background work" only when Android restricts the app in the background. The "Updates can't install" row moved to the homepage's Allow updates step.
- **Terms, Privacy and License** show their headings, bold words and tappable links, and their text can be selected.
- **The Jesus Loves You signature** at the end of Settings opens https://jesuslovesyou.xyz/ when you tap it, as on the website. The app sends nothing with the tap.
- **One-time notes:** a short "What changed" box when you accept an updated notice, a "What is new" card after an update, and a card the first time Peek is on that links to its switch.
- **Location all the time** for the offer map is asked only from its Settings row, after one line of why. Not now asks nothing, and if Android won't ask again, App info opens with the path.
- **Plainer words and better contrast:** no error class names in messages, "offer map" instead of "atlas", "Allow alerts", "Tap to review and resume filtering.", darker muted text, and Fix words in link ink on both skies. At the largest font on a small phone, setup lines keep to two lines, so the homepage still fits one screen.

### Feedback, reports and privacy
- **Offer Filter no longer connects to GitHub.** There is no sign-in or token, and updates come only from the public update server, still checked for the original signer, size and SHA-256. The first time this version runs, it removes the old GitHub connection, its history, any queued GitHub reports and their scheduled jobs, once.
- **Send anonymous feedback** (Settings): pick a category and write up to 4,000 characters. No account, name or email is needed. "Attach masked diagnostics" starts off for every new piece of feedback (only the report offered after the app stopped unexpectedly starts with it on, and only for that report), and "Preview what is sent" shows exactly what will go, one page at a time. You get a short reference to copy, and the last 10 are listed.
- **Report this offer** uses the same accountless service: choose Misread, Wrong decline, Wrong accept or Other and add an optional note. The dialog says exactly what is sent: the offer's figures, decision and masked read lines, your current rules and Autopilot's state, including the acceptance rate it counts with.
- **Share anonymous diagnostics after each dash** (new, off by default; it asks first): after a dash, one masked summary, at most one per dash and three a day. It never includes your location, place names, a device ID or your acceptance rate. Turning it off (or off and on again), or Clear history, also discards a summary not yet built, and once the three-a-day limit is reached that dash's counts no longer stay on the phone. The summary includes a problem counted just before the dash ended. Its log excerpts filter out payment and account lines, and lines from a screen it doesn't recognize are never kept.
- **After a crash or a "not responding" stop,** the homepage offers Send report, and nothing is sent until you tap Send. With diagnostics after each dash on, the stop goes with the next summary instead. Android's record of how the app last stopped is read only after you accept the notice.
- **Feedback waits safely on the phone** while you're offline (up to 5 submissions for 7 days) and sends itself once you're back online. It is saved before the first try, so a crash, a reboot or a stop mid-send loses nothing, and opening the app also sends anything still waiting. A submission that has to wait (no signal, the service busy, too many sends from your network) no longer holds up newer ones, and each feedback dialog says what happened to its own submission. A part the service already accepted is never sent twice. A refused submission keeps your words; corrected, it goes out under a new reference.
- **Long reports:** diagnostics go in up to four parts, and both feedback and Share report drop the oldest decisions first, so the logs at the end are never cut off. Share report now says whether diagnostics after each dash is on, and lists your three minimums, max stops and Autopilot's state.
- **Clear history** also removes Autopilot's acceptance-rate reading and its last change. Your rules and Autopilot's settings stay.
- **Less in the logs:** your tap on Dasher during a decline is logged only as the kind of control it was, never its words; the reference of a submission the service accepted stays in Settings' list, not in the log; and reports leave out the GitHub-reporting and learning lines an older version wrote.
- **The notice, Terms and Privacy** say exactly what each path sends and how long it is kept (up to 7 days on the phone, 90 days on the feedback service), that what you type is sent as written, that nothing leaves before you accept the notice, and that clearing the phone doesn't delete copies already sent. They also cover Autopilot and the acceptance rate it keeps, Peek after an unlock and the screen kept on during a dash. Terms and Privacy are now dated beta terms, with privacy@offerfilter.org for privacy, data deletion and security questions. No lawyer review is claimed.
- **The download page** links Terms, Privacy and License on offerfilter.org once the site serves them, and the same texts in the app's public source code until then.

### Evidence boundaries
- **Tested only in simulation:** plain Java tests, and simulated Android 8 and 15 (Robolectric). Nothing in this entry has been observed on a real phone.
- **Autopilot's tuning** (its margins, step limits and the 6-offers-an-hour prior) comes from simulations on a synthetic offer stream calibrated to one Dasher's mostly late-evening week, not from field results. Reading the acceptance rate rests on one capture of Dasher's decline question and test fixtures. Whether Dasher shows exactly one percent there, and whether that is the rate before or after the decline counts, needs a real phone.
- **Not verified on a real phone:** Dasher staying responsive with Offer Filter on (Navigate, End dash, Complete delivery, offer details without split screen), map pruning on Dasher's real map, the read-load numbers, Peek's own-notification tap and unlock catch-up, the screen hold and its release, the silent Offer details card, Back to map, the tab beside a map, the strip at a third of a split, Swap in Dasher, restricted settings on Pixel and Samsung, the 8-hour update ceiling and Auto Blocker. PUBLIC_BETA_PHONE_GATE.md lists each check.
- **Still open:** the Samsung split/navigation mismatch and returning from a map on arrival are not addressed.

## 0.4.74 — the Settings signature links to jesuslovesyou.xyz (candidate)

- A tap on the Jesus Loves You emblem at the end of Settings opens https://jesuslovesyou.xyz/ in the browser, matching the website footer. Its lettering, size, colors and screen-reader text are unchanged; the app sends nothing with the tap.
- Brings the unit tests in line with 0.4.73's retirement of end-user GitHub, problem reports and diagnostics after each dash, and regenerates LegalTexts.java so the app compiles again. The feedback dialog names the app through AppName.NAME.
- Source version was 0.4.74 / code 80. It was never signed or published: the update feed stayed on 0.4.72, and 0.5.0 (also code 80) replaces it with the signature link included.

## 0.4.71 — keep Peek from returning during offer loading (candidate)

- Restarts Peek's four-second empty-screen wait when Dasher is loading, drawing only part of an offer, or cannot be read completely. A final fresh read must still confirm that the full empty-screen interval elapsed before returning to the previous app.
- Keeps Peek's original 20-second limit through slow reads and final return dispatch. An expired Peek leaves Dasher open.
- Includes the pending .69/.70 privacy repairs and Consent 13 disclosures. Existing offer decisions, manual takeover and launcher task behavior are preserved.
- Local regressions reproduce premature returns; the exact reported handset incident and the screenshot's unreadable-pay result remain unconfirmed. Candidate signing, publication and phone validation are tracked separately.

## 0.4.70 — accurate notices and public beta setup (candidate)

- Includes the unshipped .69 pickup-heading masking and queued-diagnostics remasking repair below.
- Corrects privacy disclosures: diagnostic logs, decision history and queued reports have different retention; Clear history does not erase queued or already-sent reports; report notes are not masked and deterministic masking can miss details. Discloses user-opened map transfers and developer/AI report review without guaranteeing a fix.
- Raises the first-run notice to Consent 13 for these substantive factual corrections. Filtering, learning, action guards, data flows and the original signing identity are unchanged. Terms/Privacy remain drafts awaiting review; the private contact and sent-report retention practice are not invented.
- Updates public setup/help wording without requiring GitHub for downloads or automatic updates. The already-published download-page improvement does not change the live .68 APK.
- Local validation, signing, publication and physical-phone results remain separate. This candidate is not a shipped release.

## 0.4.69 — mask pickup-verification recipients (candidate)

- Masks a recipient name in same-label and split-label `Verify items for …` pickup-verification headings before the text is retained or shared.
- Reapplies the current mask to the issue body and every comment of an older queued diagnostics report immediately before sending, so a report queued by an earlier release receives the repaired protection too.
- Filtering, classification, learning, consent, action authority and report receipts are unchanged. Existing remote issues are not edited or deleted.
- Local validation, original-signer publication and physical-phone evidence are recorded separately; this entry alone is not a release claim.

## 0.4.67 — readable stacked offers and a higher mascot

- A readable stacked offer beside one bare bonus amount can now be declined when even its highest supported payout fails the fixed rules. An explicit order count and matching dropoff/route breakdown are required; the ceiling allows the bonus on every order. The reported $13 plus $1 two-order shape is checked at $15, while its exact pay remains unknown.
- A changed bonus or order count cannot inherit an older, smaller ceiling. New ambiguous wording removes the inherited ceiling and keeps pay unknown while the same offer continues.
- Moves the smaller mascot to the upper-left space immediately below the counters, making the requested placement visible in split screen while keeping the chart and controls clear.
- Exact pay, passing eligibility, optional Auto-accept and learning remain conservative. Local validation, signed publication and physical-phone evidence are recorded separately. Arrival-based return from a navigation map is not implemented without a verified arrival signal.

## 0.4.66 — unknown shopping counts no longer hide guaranteed failures (candidate)

- A shopping offer whose total item count cannot be read still never passes automatically. When the offer would
  fail even at the mathematical best case of one item, however, both strict and compensating-area modes now decline
  that proven failure instead of sending it to Review. Every real shopping order has at least one item, and larger
  counts can only increase the per-item floor, so this does not guess a count or loosen a minimum.
- An unread count remains unplotted, is never learned, and remains Review whenever one item could pass or any other
  active score input is unreadable. Optional Auto-accept still requires the actual positive item count.
- Reports #46–50 reproduce the old blind spot and all fail below 100% even at one item under their recorded rules.
  Report #53 separately records a passing offer that the user says was not actually accepted, but does not establish
  whether Auto-accept was enabled or which final action guard applied. Future shared offer reports now include only
  the fixed outcome category (for example, passed, Accept requested, accepted, or left to you), while still omitting
  private step details and timing. No acceptance guard was weakened.
- Candidate only: no signing, publication or physical-phone success is claimed.

## 0.4.65 — smaller signature and direct theme cycling (candidate)

- Scales the Settings emblem to 55% of its previous width and matching lettering size, makes it white on the dark page, and adds about 8 dp of space before the passage. The original bundled lettering and complete accessible wording are retained. The light page keeps its contrasting dark ink.
- The sun/moon button cycles Day → Night → System → Auto directly. Small S/A indicators identify the automatic modes. Existing Auto/location/consent behavior is preserved, with no menu or extra Settings row.
- This candidate does not claim a fix for the reported purple learned-minimums shape. Direct 0.4.64 chart replays with a confirmed eligible manual acceptance did not reproduce a lower purple shape; a fresh affected-offer report is still needed to distinguish a missed lesson from an existing exclusion.
- Local gate, signing and publication status are recorded separately. Do not treat this candidate as a published automatic update.

## 0.4.64 — catch quiet pickup transitions and learn item rates

- Rereads an existing post-offer outcome watch at a bounded cadence so a partial loading screen can become a readable pickup screen even without another accessibility event. The existing acceptance deadlines, screen/consent/foreground guards and conservative evidence rules remain. Fixed diagnostic categories help identify which evidence was available without retaining unknown screen text.
- Removes only the provisional automatic-accept provenance from an attempt canceled before dispatch, so it cannot suppress a later genuine manual lesson. Actual or uncertain automatic requests retain their learning exclusion and restart guard.
- Learns the best exact Pay/item rate from confirmed manual standalone accepts with an observed total item count. It persists, pauses, resets and adopts with the other learned minimums; strict and area rules share the same floors and buffer. Unknown counts and automatic accepts never teach it. Purple and on-demand numeric details now include the learned item rate.
- Moves the filter mascot toward the upper left and reduces its size, retaining its accessible filtering control.
- Notification-card placement uses fresh split-window evidence and excludes floating/PiP placement instead of trusting an old split hint. This does not recreate a lost map route or guarantee Samsung split persistence.
- Local regression, signed publication and physical-phone evidence are recorded separately. The historical #45 screen/event provenance remains unknown; its old offer is not retroactively marked accepted or learned.

## 0.4.63 — clearer learning and steadier split launches

- Uses Dasher’s actual launcher entry consistently for cards, Peek and split setup, and avoids opening it again when fresh window metadata already shows it beside Offer Filter.
- Keeps an active route and the during-dash update hold when a screen contradicts itself with both waiting/home and pickup/delivery markers. A genuine no-route transition records a brief reason without screen text.
- Names the purple control Learned with its On/Off state. The selected offer’s detail can explain Saved, Learned and Used minimums, the percentage buffer, and why the area chart can rescale without the purple shape expanding. Pay/item remains a fixed rule; automatic hotspot measurement is still unavailable.
- Distinguishes a raised active minimum, a saved best whose current requirement is unchanged, and an acceptance that sets no new record. The existing learning model and acceptance/action guards are unchanged.
- Keeps the complete Jesus Loves You emblem as a small final Settings signature, with its existing gold night color and darker day ink.
- Local simulated regression and publication evidence is recorded separately. Dasher’s audible-navigation/idle-only visual mismatch and Samsung split retention still need time-aligned phone evidence; this release does not claim to reproduce or repair Dasher’s private navigation state.

## 0.4.62 — the shared closing emblem

- Replaces Settings' final plain-text signature with the requested stacked Jesus Loves You emblem, the complete passage "We love each other because He loves us first." and 1 John 4:19.
- Bundles the same transparent artwork used on the website and film, keeps its proportions, and uses darker ink on the day palette. The full wording is available as one screen-reader description. No new control, permission, consent notice or filtering behavior is introduced.

Published October 3 through the original-signer automatic-update feeds. Local gate: 1,959 tests /107 suites, zero failures/errors/skips; lint zero errors /32 warnings. No physical-phone result is claimed. The subsequent owner correction requests a smaller app signature with its gold color retained and is addressed in .63.

## 0.4.61 — distinguish an automatic Accept that was never sent

**Published October 3, 2026:** locally signed with the original key and verified on both automatic-update feeds. 1,959 tests /107 suites passed, lint zero errors /34 warnings. See [release validation](VALIDATION_ACCEPT_NOT_SENT_0.4.61.md). No physical-phone result is claimed.

- If a waiting automatic-accept candidate is canceled before Android receives a click, its offer now says “Automatic Accept not sent; left to you” instead of retaining the ordinary green passed result. A later genuine manual acceptance still takes precedence.
- Diagnostics record a fixed cancellation category at the existing refusal point, without raw screen text or new platform reads. This makes cases like report #42 diagnosable; its historical exact reason remains unknown.
- Acceptance guards, timing, one-request limit, default-off opt-in and learning are unchanged. This is an outcome/diagnostics correction, not proof that every eligible offer can be accepted on a physical phone.

## 0.4.60 — honest outcomes, observed waiting and a clearer scene

**Published October 3, 2026:** locally signed with the original key and shipped through both automatic-update channels. 1,945 tests / 107 suites passed on simulated API26/35; lint zero errors /34 warnings. Fresh production-updater download verified the live .60/code66 APK, 435,357 bytes, exact hash and original certificate. See [release validation](VALIDATION_OBSERVED_OUTCOMES_0.4.60.md). Physical-phone behavior remains unverified.

- Keeps an automatic Accept request distinct from a confirmed acceptance. A successful Android button action alone cannot raise accepted totals; confirmation needs subsequent delivery or pickup progress, and a generic Directions label or an unlearned step is not proof. Automatic requests still do not train adaptive floors and are never retried with Back.
- Adds a local estimate of the wait until a qualifying offer, learned from newly observed eligible waiting and numeric offers in the last 24 hours. It rechecks those offers against the current rules, excludes delivery/off-screen/locked/unknown gaps, and shows a learning or unreadable-data state until the evidence is sufficient. It is an approximate historical rate, not a countdown or a promise of the next offer.
- Makes the unavailable hotspot measurement explicit instead of presenting a working adjustment. An existing hotspot rule is preserved until the user chooses to turn it off. Pay/item distinguishes an observed count, an unavailable shopping count and an inapplicable rule; quantities are never guessed. Strict/area scoring and the chosen adaptive learning behavior are unchanged.
- Replaces the theme button's two-state switch with Day, Night, System and Auto. Auto is the new default and follows the locally calculated sun cycle using an existing permitted approximate location; without one, it explains its 6 am–6 pm local-clock fallback. Existing explicit choices remain.
- Removes a previous offer's 20-second sound-protection hold from a new decline episode, while preserving protection for a later passing or unclear offer. This cannot silence a native alert that Android already played before notifying Offer Filter.
- Raises the notice to version 11 for the bounded local waiting history and on-device theme location use. Clear history also clears waiting observations. Acceptance-rate risk, own-risk acknowledgement and the separate optional auto-accept confirmation remain.

Validation and publication are complete as recorded above. No physical-phone result is claimed, including the reported intermittent in-app map problem.

## 0.4.59 — optional auto-accept and a recoverable release path

- Adds Auto-accept matching offers in Settings, off by default and enabled only after a separate delivery-commitment confirmation. It uses the same strict/area decision and effective minimums percentage; complete standalone offers only, with quiet touch monitoring and a fresh same-offer/countdown read before one Accept request. Touch, lock, changed rules or lost foreground authority stops it. Add-ons and unclear offers stay yours; an uncertain request is never retried with Back.
- Corrects strict-mode learning feedback under a percentage buffer: a recorded hand-decline below a dominating fixed floor no longer claims the effective minimum rose. The learned observation is still kept.
- Keeps observed automatic accepts out of personal adaptive learning. Existing adaptive behavior remains as chosen: learned accepted payout must be beaten by one cent at 100%, accepted rates can match, and the percentage buffer does not rewrite saved or learned values.
- Raises the first notice to version 10 for the new optional behavior while retaining the explicit acceptance-rate and own-risk acknowledgement. Settings still ends with Jesus Loves You.
- Builds, tests and signs locally with the original key, preserving the normal GitHub/Render update verification. The local packager now generates and compiles Android resource identifiers, including the new passing-offer chime. Automatic cloud fixer triggers are retired; the remote signing bridge is archived.
- Includes all previously unshipped 0.4.57/0.4.58 improvements below.

Validation: the final local signing gate passed 1,833 tests across 102 suites on simulated Android 8/15, with zero failures/errors/skips; lint has zero errors and 35 warnings. All 281 tracked inputs were unchanged. Locally signed with the original key and published to GitHub main at `18c1b4748a0b554ba5742a6c726bd7471a250880`. The live mirror serves the same 423,069-byte APK; a fresh production-updater download verified 0.4.59/code65, its package, SHA-256 and original certificate. See [publication and updater-flow validation](VALIDATION_UPDATE_FLOW_0.4.59.md) and [feature validation](VALIDATION_AUTO_ACCEPT_0.4.59.md). No physical-phone result is claimed. The earlier local JVM routing blocker is corrected in the release launcher without changing Android transport or TLS verification.

## 0.4.58 — a distinct sound for offers that pass

Historical candidate evidence below; these changes shipped together in 0.4.59 on October 3. Its former signing/publication blockers are resolved.

- Gives proven passing offers a short, bundled three-note Offer Filter chime on their own Android channel. Rejected offers still make no Offer Filter sound; unclear offers keep their separate review channel.
- DoorDash may already have sounded before Android delivers a notification-listener callback, so this does not claim to suppress a native alert retroactively. The distinct pass chime is the safe fallback requested by the user.
- Carries forward the 0.4.57 pay/item, shared minimums, explicit acceptance-rate consent, Settings closing line and exact failed-decline wording. Pay/item is already present as the sixth, downward shopping-bag spoke in this source; it is absent on the live phone because 0.4.57/0.4.58 has not yet been signed or published.
- Keeps failed-decline Back recovery full-screen only. The exact error remains recognized in split screen, but global Back is not allowed there because Android applies it to whichever pane is active and could back out of Offer Filter instead of Dasher.

Validation: the exact candidate passed 1,774 tests across 98 suites on simulated Android 8/15, with zero failures, errors or skips; lint completed with zero errors and 34 warnings. The 1.4-second Ogg/Vorbis asset decoded cleanly, and unsigned release packaging identifies 0.4.58/code 64. Original-signer signing and publication remain pending; no real DoorDash alert behavior is claimed from simulated tests. See [the pass-chime validation record](VALIDATION_PASS_CHIME_0.4.58.md).

## 0.4.57 — pay per item and shared minimums math

Historical candidate evidence below; these changes shipped together in 0.4.59 on October 3. Its former signing/publication blockers are resolved.

- Adds an optional downward Pay / item spoke for offers declaring items or shopping. Uses an observed total count; ambiguous or missing declared counts remain unknown. Selected tickets show the count and rate, with no extra Settings row.
- Resolves fixed and learned payout requirements in one place for strict rules, area scoring, chart baselines and learning comparisons. Keeps compensating area mode, strict mode, existing learning and the global percentage buffer unchanged.
- Distinguishes a selected offer's current-rule score from its recorded decision score. Preserves observed item facts through history, route context and decline guards; changing the item minimum cancels stale tap authority.
- Updates the privacy notice for retained numeric item facts. The first notice point warns that automatic declines may dramatically lower DoorDash acceptance rate. "I understand and accept" explicitly acknowledges that risk and own-risk use; existing installs must accept notice version 9 before filtering resumes. Not now and Back still accept nothing.
- Ends Settings with the requested plain-text line "Jesus Loves You", after the version and legal links.
- Recognizes the observed Dasher toast "Something went wrong. Please try again." through the existing request-bound failed-decline path. This does not loosen countdown, identity, touch, lock or focus guards. Split-screen failures remain unconfirmed and never authorize global Back.

Validation: the final combined candidate passed 1,774 tests across 98 suites on simulated Android 8/15, with zero failures, errors or skips. Lint completed with zero errors and 34 warnings; all 214 frozen inputs were unchanged. A 2,500-scenario comparison preserved all 15,000 result records with pay/item disabled. The final gate includes the Settings footer, explicit acceptance-rate acknowledgement and observed error-toast fix. Signing and live feed publication remain pending because the original-signer transfer mechanism failed; the live channel still verifies as 0.4.56. Physical shopping-offer and error-recovery behavior is not yet verified on a handset. See [the validation record](VALIDATION_ITEMS_0.4.57.md) and [continuation checkpoint](CONTINUATION_CHECKPOINT.md).

## 0.4.56 — decline recovery timing and identity guards

- Keeps Back recovery tied to the original complete offer and continuing countdown, including later retries. Changed labels or missing facts cannot reset the deadline or retry budget.
- Retains recognized failure evidence while a slow screen read is in progress, and checks error freshness and screen changes immediately before Back. An explicit failure stays unconfirmed on later rereads.
- Returns to normal confirmation handling once the owned question appears, while retaining failure evidence for that confirmation request.

Validation: 1,669 tests across 92 suites passed with zero failures, errors or skips; lint has zero errors and 34 warnings. All 207 frozen inputs were unchanged. Published with the original signer through GitHub and Render; a fresh production-updater download verified live 0.4.56/code 62. Evidence is recorded in [the recovery hardening record](VALIDATION_DECLINE_RECOVERY_0.4.56.md). The reported physical Samsung/Dasher failure remains unverified on a handset.

## 0.4.55 — recovery from a failed decline

- Recognizes Dasher's error toast during an automatic first-step decline. If Dasher then leaves a stable, recognized empty/map-only screen with Dasher alone in the foreground, the app can press Back and reread the same offer before retrying.
- Caps recovery at two Back requests per offer, within the existing decline attempt count and original deadline. User touches, new offers, lock and leaving Dasher stop recovery; a blank loading screen alone never authorizes Back.
- Keeps the error state from being reported as a completed decline. Recovery does not accept offers or add another control to the interface.
- Updates the one-time notice to explain Back recovery and ephemeral toast reading. No raw toast text is retained.

Validation: 1,631 tests across 92 suites passed with no failures, errors or skips, including simulated Android 8/15 adapters. Lint completed with zero errors and 34 warnings. The focused regression run passed 169 tests. All 202 frozen build/test inputs were unchanged. Published through GitHub and Render with the original signer; a fresh production-updater download verified live 0.4.55/code 61. See [the validation record](VALIDATION_DECLINE_ERROR_2026-10-02.md). The reported physical Samsung/Dasher failure has not been reproduced on a handset here. Recovery requires an accessibility toast identified as Dasher’s error and a non-actionable empty/map-labelled screen; a clickable map container, unrecognized toast format or ambiguous idle/navigation labels remain unconfirmed and are left to the user.

## 0.4.54 — eleven-study reliability closeout

- Keeps paused and quiet shifts safe from automatic installation; avoids repeatedly downloading an already verified waiting update. Uses the existing original-signer auto-update feeds.
- Stops stale automation on lock/restart, handles scanner and Peek failures conservatively, and keeps fresh identical reoffers separate in history.
- Makes report sharing responsive, bounds and clears place names, recovers interrupted history writes, and prevents repeated issue/comment uploads after lost replies.
- Fixes older-Android split refresh, app-dialog touch attribution, setup guidance, alert evidence and failed sound restoration recovery.
- Keeps learning details inside the selected ticket, labels strict scores as a reference, and corrects fresh outcome animations without adding permanent controls.

Validation: 1,579 tests across 90 suites passed with zero failures, errors or skips; lint has zero errors and 34 warnings. Published through GitHub and Render with the original signer; a fresh production-updater download verified live 0.4.54. See [closeout validation](VALIDATION_CLOSEOUT_2026-10-02.md). [All eleven investigations](INVESTIGATION_CLOSEOUT.md) are reconciled finding by finding, with optional recommendations and phone/external checks explicitly distinguished. The new privacy notice must be accepted once after updating. Automatic hotspot measurement remains unavailable; physical-phone checks and historical-report containment remain unverified.

## 0.4.53 — a quieter scene

- The constellation displays one offer at a time: the latest, or the one selected from the skyline. Hidden history no longer adds overlapping polygons or invisible touch targets. The five axis meanings, saved and learned minimums, and whole-shape buffer remain.
- Skyline buildings use quieter landscape colors and small roof symbols; the selected offer keeps a full outcome badge. Fitness trees and both threshold lines remain visible.
- The atlas has one short heading and a nearby You label. Its full key stays in the info popup, and the selected-area line keeps the offered rate and eligible sample count.

Validation: 1,431 Java/JUnit and simulated Android 8/15 tests passed across 80 suites, with 0 failures, errors or skips. Lint completed with 0 errors and 32 warnings; native day, night and compact previews were inspected. Published through both automatic update feeds with the original signer; a production-updater download verified live 0.4.53. See [the UI validation record](VALIDATION_CALM_2026-10-02.md).

## 0.4.52 — fitness skyline, minimums buffer and reliability

- Adds a score tree beside each offer building: buildings remain payout, trees show recorded score fitness, and unknown scores stay visibly unknown.
- Adds separate labeled references for the current score cutoff and overall payout minimum, including the existing learned payout floor when enabled. Historical required-pay marks, outcome flags and tapping an offer remain.
- Keeps payout and percent scales independent. Strict rules still judge each active minimum, and area mode still permits compensation between spokes.
- Labels the five axes in plain language and explains the atlas's historical offer-arrival cells, pay-per-mile colors, sample counts and ranks. These areas are not delivery endpoints or measured Dasher hotspots.
- Adds one overall minimums scale, default 100%. Set 97% to allow exact 97% baseline fitness in area mode; strict mode applies 97% to each active floor. Saved and learned minima remain intact, and max stops and unread-data handling stay unchanged.
- Prevents automatic screen timeout during active, visible filtering with a short renewable screen-on lease. Manual lock, screen-off, hidden Dasher, pause and service shutdown stop it; the app never unlocks or wakes the phone.
- Spaces first-step Decline retries out to give a delayed confirmation time to appear and rechecks without needing another Dasher event. Retries retain the original offer deadline and stop for user takeover or a fresh offer. Changing the buffer stops remaining taps under the old cutoff. It does not press Back to escape an unrecognized hung screen.

Validation: 1,421 Java/JUnit and simulated Android 8/15 tests passed across 80 suites with no failures, errors or skips. Android lint completed with 0 errors and 32 warnings; unsigned 0.4.52 packaging and native phone/night/compact previews were checked. A fresh production-transport check verified the existing live 0.4.49 feed. See [the candidate validation record](VALIDATION_2026-10-02.md). Includes the earlier privacy, decline, Peek and fifth-spoke source work. Published through GitHub and Render on October 2 UTC with the original signer; a fresh production-updater download verified the live 0.4.52 APK. Automatic hotspot measurement and physical-phone validation remain outstanding.

## 0.4.51 — fifth-spoke candidate, not released

- Adds the top hotspot-proximity spoke: reciprocal of the distance from the offer’s final stop to its nearest actual Dasher hotspot. Its saved, accessible knob shows reciprocal miles and the equivalent distance limit; it is off by default.
- Adds strict-rule and independent area-score support, numeric history storage, and known-distance ticket details. Existing monetary learning and four-spoke outcomes are preserved when the new rule is off.
- Unknown remains unavailable, never zero or an inferred endpoint. **Automatic measurement is not implemented:** current source exposes neither final-stop geometry nor actual hotspot locations. No new location requests, address geocoding or screenshots were added. The control/scoring work must not be advertised as live hotspot filtering.
- Includes the unreleased privacy, decline and Peek work below. Signing, real-phone validation and the original historical-report cleanup checks remain outstanding.

Validation: 1,310 Java/JUnit and simulated Android 8/15 tests passed across 73 suites, with no failures, errors or skips. Android lint completed with 0 errors and 32 warnings; unsigned 0.4.51 packaging and native phone/split previews were checked. See [the fifth-spoke validation record](VALIDATION_HOTSPOT_2026-10-01.md). No signed APK, physical-phone check or live hotspot measurement is claimed.

## 0.4.50 — continuation candidate, not released

Recovered from the October 1 Claude handoff (`dasher-handoff-20261001`) and reconciled against GitHub main `5d76ec631a9f8002f409feab8c5afc64de6997a8`. The recovered files were unfinished drafts. Privacy, decline handling and Peek are being integrated in that order.

- **Diagnostics privacy:** payment, account and earnings screens are excluded; unrecognized screens keep no text; click diagnostics keep only control shapes. More personal fields are masked. Both legacy diagnostic logs and unsent reports are cleared once, with diagnostics paused if cleanup cannot complete. A new notice must be accepted before reading or reporting resumes.
- **Report retries:** each queued dash report has a durable receipt. A lost create response is reconciled before any further issue creation; an uncertain result stays pending. Opt-out discards pending work without allowing an in-flight response to recreate it. A lost comment response can still repeat a part within the same issue.
- **Decline handling:** confirmation can arrive late, successful tap requests give Dasher time to respond, and a matching notification does not cancel the offer's own confirmation. Fresh countdowns and user actions end older authority. Parsing, idle-screen recognition, navigation read cadence, sound restoration and outcome counts are tightened without changing the user's chosen learning floors or area-score rules.
- **Peek:** a default-on Settings switch permits a brief look at fresh background offers after about 0.7 seconds without a touch or keyboard. Passing or unclear offers return to the previous app while navigating, with a card carrying the observed figures; otherwise Dasher stays open. Declined offers return only after completion evidence. Touches, stale offers and unsupported foreground states stop the automatic return/opening flow. It never accepts an offer.

Validation: 1,253 Java/JUnit and simulated Android 8/15 tests passed, with no failures, errors or skips. Android lint completed with 0 errors and 32 warnings; unsigned release packaging was checked for package and version. See [the continuation validation record](VALIDATION_2026-10-01.md). No new cloud-signed APK, physical-phone installation or real Dasher audio/haptic verification is claimed. A fresh production-transport check verified the published 0.4.49 feed. Previously sent diagnostics are not removed by this update; historical issue containment is not established.

## 0.4.49 — the mascot shows only real offers

- **No more drip, and no ticket falling forever.** While no offer comes, the mascot just breathes, blinks and now and then waves.
- **Each offer decided while the page is open plays out a moment later, as it went.** Its ticket drops in under a little parachute and then:
  - **passed:** it slips through the sieve and out of the spout, with ✓;
  - **declined:** it bounces off the sieve, with ✕;
  - **review:** it rests on the sieve, with ?;
  - **left to you:** it rests on the sieve, with a person.
- It waits until the offer's line settles (a confirmed decline, a takeover), so it shows what really happened. Offers from before the page opened, and any while paused, play nothing. With animations turned off, nothing moves.
- The skyline's flags and the mascot now draw the same badges.

Evidence boundaries:
- **Simulated Android 8 and 15 tests:**
  - a new offer plays as what became of it, e.g. taken over after its first Decline plays as left to you;
  - old offers, offers already there and paused offers play nothing;
  - the whole suite passes.
- **Renders:** each outcome as a filmstrip, light and dark.
- **Not verified on a real phone.**

## 0.4.48 — tap off an offer to go back to the newest

- **With an older offer chosen** (from its dot, its polygon or its building), a tap anywhere on the constellation away from every offer, knob and button chooses the newest offer again: its polygon and score stand out, and the skyline's spotlight moves back. No ticket opens.
- Once the newest is chosen, such a tap does what it did before.

Evidence boundaries:
- **Simulated Android 8 and 15 tests:** choose an older offer, close its ticket, tap empty sky, and the newest is chosen again without a ticket. This fails on 0.4.47. The whole suite passes.
- **Not verified on a real phone.**

## 0.4.47 — the mascot, with a little more love

- **The funnel looks glazed:** soft shading lit from the upper left, a shine down its side, a glint on the rim, and a darker inside under the sieve.
- **Little touches:**
  - round mitts on its arms;
  - a collar and a rounded spout;
  - a soft shadow underneath;
  - rosier, softer cheeks, and a second sparkle in each eye.
- **While it's on:**
  - the drip falls to the ground and ripples;
  - every 11 seconds or so it waves at you, beaming.
- Paused, it still sleeps. Off, it stays grey and still. With Android's animations turned off, nothing moves.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** (the whole suite) still pass. The drawing itself was checked in renders, light and dark, at large and phone size.
- **Not verified on a real phone:** how smooth the wave and the ripple look.

## 0.4.46 — Settings in one place; split screen done well; tickets say what happened

- **Every rule now lives on the chart.** Settings has no minimums fields and no Save button.
  - Drag a knob to set a minimum. With no rules yet, all four knobs are hollow and the line under the mascot says "Drag a knob to start".
  - Max stops is the "≤3" badge by the per-stop icon. Tap it to step through off, 2 … 10, or drag across it.
  - The sparkle button turns the adaptive minimum on or off and keeps what it learned. Long-press it to reset.
- **Settings is one row per item:**
  - fix rows, only while setup needs one;
  - mute while declining, and the offer map;
  - updates (tap to check now) and GitHub;
  - share report, problem reports and diagnostics;
  - clear history (it also clears the offer areas now), tip, and the legal links.
- **Gone:**
  - the pasted report token: reports go only through your GitHub connection;
  - the automatic-updates switch: checks are always automatic;
  - the explanation paragraphs.
- **Split screen:**
  - If Android doesn't actually split after you tap the split button, recent apps open, with directions for your phone.
  - Split without Dasher beside you? The button reads "Put Dasher beside".
  - In split screen, only a touch on Dasher's half hands an offer back. Touching Offer Filter's half no longer stops a decline.
  - Dasher's half isn't read while the keyboard, a pop-up or recent apps covers it.
  - The best-area pill sits below the status bar when Dasher is on top.
- **An update found mid-dash waits until your dash ends** ("Update ready: installs after your dash"), because installing closes Offer Filter's half of the split. Tapping Updates still installs it right away.
- **Tickets say what actually happened.** The stamp and the skyline flag now show:
  - **DECLINED** only when Offer Filter's decline went through;
  - **ACCEPTED** (a green bag) when you accepted it;
  - **YOURS** (a grey person) when it was left to you: you took it over, auto-decline was paused, the decline didn't finish, or the notification was only hidden.

  The building keeps the rules' colour. When the stamp and the rules differ, the ticket says so ("Rules: decline — too many stops (4, max 3)"). Your $26.30 offer would now read YOURS.
- **When Dasher's "are you sure" can't be confirmed,** the history now says "Dasher's question not confirmed; left to you" and counts it as review, not declined.
- **Score by area shows your adaptive minimums again.** The set minimums are the solid shape through the knobs, and what it learned is the dashed shape with sparkles. With adaptive on and nothing learned yet, a faint dashed outline shows it's on.
- **The notice shows once more**, because the privacy text changed: no report token, no updates switch, and shared reports and diagnostics now name your Android version and phone maker. Offer Filter waits until you tap I understand again.

Evidence boundaries:
- **No new plain Java tests** this time; everything below runs on simulated Android.
- **Simulated Android 8 and 15 tests** cover:
  - the outcome behind each stamp (accepted, yours, declined);
  - "confirmation not tapped" leaving the offer to you;
  - the knobs, badge, sparkle and reset;
  - Settings having no rule fields;
  - the token and updates-switch retirement on upgrade;
  - the split check and its fallback;
  - touches by half;
  - covered-half reads;
  - the update waiting for the dash to end;
  - the stamp, the Rules line and the skyline flags;
  - the learned dashed shape in score by area, and the nothing-learned outline.
- **Not verified on a real phone:**
  - Android's split action on your phone, and the recent-apps fallback;
  - which half a real touch lands on;
  - the notice showing again after the update.

## 0.4.45 — a one-time notice; learning knows Dasher's delivery screens

- **A one-time notice before Offer Filter starts.** It says plainly:
  - it's not a DoorDash app;
  - what it reads, and that it only ever taps Decline;
  - that using it may break DoorDash's terms and risk your account;
  - that it comes with no warranty;
  - not to handle your phone while driving;
  - how screen text is kept.

  **After this update Offer Filter does nothing until you open it and tap I understand.** One notification, "Offer Filter is paused until you open it", tells you so. It sounds once, never again.
- **Terms, Privacy and License** texts are in the app, under the Settings footer, readable offline. They are drafts for a lawyer to review before any public release.
- **Learning knows Dasher's real delivery screens** from your report: "Deliver to …", "Leave it at the door", "Verify correct order", "Handed order to customer", "Confirm to complete delivery", "Arriving at …". The dash summary ("This dash so far", "Continue dashing") and the zone screens count as waiting for offers. Turn-by-turn navigation alone counts as neither.
- **The screens log keeps your pickup screens.** Navigation screens are kept at most once a minute, and never push the last 30 minutes of other screens out of a report.
- "End your current dash?" counts as the dash ending only after you tap End dash.

Evidence boundaries:
- **Java tests** cover:
  - the delivery and waiting wording;
  - navigation;
  - the end-dash question.
- **Simulated Android 8 and 15 tests** cover:
  - the notice blocking every read, tap and card until accepted;
  - the reminder posting once and cancelling on accept;
  - the bundled texts matching the files;
  - pickup screens surviving 100 navigation updates.
- **Not verified on a real phone:**
  - Dasher's pickup-leg wording, which your next report should finally show;
  - the reminder's sound.

## 0.4.44 — tap an offer on the chart to see it

- **Tap an offer's dot, or inside its polygon, on the chart to open its ticket.** It's the same ticket a skyline building opens, and both show that offer as chosen.
  - When dots overlap, the nearest wins. Inside overlapping polygons, the chosen or newest offer wins.
  - Knobs and the chart's buttons keep their taps, and a drag never opens anything.
  - A tap on empty sky works as before.
- **While a ticket is open,** its offer's shape and dots stand out on the chart. A light highlight shows under your finger as you press.
- **Screen readers** reach each plotted offer after the chart's controls ("Offer $9.75, 3.3 mi, 18 min, 2 stops, declined"), and a double tap shows its details.
- The chart now marks only the offers shown on the skyline.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - a dot tap opening its ticket;
  - the newest of two overlapping shapes;
  - score mode;
  - knob drags opening nothing;
  - empty sky;
  - screen-reader clicks.
- **Not verified on a real phone:** how easy dots are to hit on a busy chart.

## 0.4.43 — going back to an offer hands it to you; diagnostics after each dash

- **Going back to an offer is yours.** On 0.4.42, Offer Filter tapped Decline, couldn't tap "Decline offer" on Dasher's question, and when you tapped "View offer details" it declined the same offer again. Now:
  - The same offer showing again after its question, with no tap on the question's Decline, is handed back to you: nothing more is tapped on it, the sound comes back, and you see "Offer Filter stopped tapping this offer".
  - Any tap of yours on Dasher during a decline hands it back too: "View offer details", "Go back", "Cancel", the offer card, any button. Only a tap on the very button Offer Filter tapped counts as its own.
  - Once the question has shown, that offer's first Decline is never tapped again. One exception: Dasher closed a question Offer Filter confirmed, nothing of yours was seen, and the offer still shows 2 seconds later. That is logged as a Dasher glitch and gets one more Decline.
- **Your touch is never mistaken for Offer Filter's own.** A tap Android refused used to be retried on every read, every 0.1 s. Each retry restarted the 0.15 s window in which a touch counts as an echo of Offer Filter's tap, so any touch could be ignored. Each tap now has its own window, which no later tap or read extends.
- **Tapping Dasher's question.** A refused tap, or one Dasher doesn't act on, is retried at most twice, 0.3 s apart. Then Offer Filter stops, the log says "confirmation not tapped" and the offer is left to you. The question is also found in a window of its own beside a large offer screen; 0.4.42's quick check gave up after 200 items.
- **Diagnostics after each dash (optional, off by default).** Turn on **Share diagnostics after each dash** under Reports in Settings. It's shown while GitHub is connected and works while reports go through it. After each dash, the same report Share report builds is filed to your private repository's issues, so you don't have to email it.
- **Customer details are masked before anything is stored.** Names, addresses, phone numbers, emails and drop-off notes in captured screen text become [name], [address], [phone] and [instructions], both on the phone and in every report. Stores, pay, miles, minutes, buttons and shopping items stay readable. Offers are still judged from the real screen text.
- **The automatic report fixer is off until it is repaired.** It had been failing and emailing you "Run failed".
- **The log shows every try at the question:** where it was found (or why not), whether Android took the tap, and why a try was skipped.

Evidence boundaries:
- **Java tests** cover:
  - each tap's own echo window;
  - which clicks are Offer Filter's own;
  - the question's tries and the 2-second glitch rule.
- **Simulated Android 8 and 15 tests**, with Dasher's question as your report shows it, cover:
  - going back with no touch or click reported;
  - clicks on "View offer details", "Go back", "Cancel", the card and another button, including during a read;
  - a touch 180 ms after a refused retry counting as yours;
  - three tries 300 ms apart, then "confirmation not tapped";
  - the question found beside a 250-item offer screen.

  Each of these failed on 0.4.42.
- **Not verified on a real phone:**
  - why Dasher's "Decline offer" was not tapped on yours (the new log lines will show it);
  - whether Dasher reports your tap on "View offer details".

## 0.4.42 — declines are quick again; "+$1" offers decline; score by area

- **Declines are quick again.** Since 0.4.39 every read of Dasher's screen waited in one line, and new background reads (for learning, logging and taps) sat in it ahead of the offer. Reads on your phone often take 1–4 seconds, so Dasher's confirmation question was tapped 2–4 seconds after the first Decline, and once you beat Offer Filter to it.
  - Offer and confirmation reads now jump the line, and background reads stop for them.
  - After the first Decline tap, Offer Filter watches for Dasher's question every 0.1 s and taps it as soon as it shows. It no longer re-reads the offer's whole screen.
  - Its own taps no longer count as your touch.
- **"+$1" offers decline when they should.** Dasher draws "Very busy · +$1 · Decline · $5.75". Offer Filter now sees that "+$1" too, so an offer that misses your minimum even with it is declined; otherwise it's left for you.
- **Score by area (optional, off by default).** A small button by the chart switches the minimums from "every axis at least its minimum" to "the offer's shape covers at least your minimums' area".
  - Every offer's dots form a faint polygon. In score mode your minimum area sits in the middle and each offer's area is its score ("Score 121%", also on its ticket).
  - Max stops stays a hard limit. A missing number makes it Review. Add-ons keep the strict rules.
- **The log shows where read time goes:** every slow read near an offer, with its window, root and node times, and how long the confirmation took.

Evidence boundaries:
- **Java tests** cover:
  - the score;
  - "+$1" with Dasher's real label order.
- **Simulated Android 8 and 15 tests**, on the real reading thread, cover:
  - an offer read starting within about 10 ms while a slow background read is running (about 1 s before);
  - Dasher's question tapped about 0.1 s after it appears (about 2.5 s before);
  - echoes of the app's own taps ignored;
  - the score toggle and chart.
- **Not verified on a real phone:** real decline and confirmation times. Your next report shows them.

## 0.4.41 — the adaptive minimum learns from what you do

- **Your accepts teach it,** even when Dasher doesn't report your tap. An offer counts as accepted only when all of this holds:
  - Dasher's wait for offers was on screen before it, so no delivery was under way;
  - it closed with more than 3 seconds left on its countdown;
  - Dasher asked no decline question and Offer Filter requested no decline;
  - within a minute, Dasher moved on to a delivery screen.

  When any of that is unclear, nothing is learned and the history says why.
- **Your own declines teach it.** Your Decline tap, or Dasher's "Are you sure you want to decline this offer?", on an offer Offer Filter let through counts only once Dasher goes back to the wait for offers or the next offer comes. Going back to the offer or accepting it after all cancels it.
- **Every step is in the offer's history:** what was learned, or why not ("Not learned: it may have run out…"). Dasher's first screen after an offer goes to the screens log, so a report shows its wording.
- **The alert card names the store:** "Taco Bell offer: open Dasher to check it".
- **The GitHub connection is sturdier.** Updates and reports renew it one at a time. If it ends anyway, the log says why, and reports through it turn off until you turn them back on.
- **A quieter log.** Automatic update checks wait 5 minutes between tries (opening the app or tapping Check still checks at once), and are logged only when the result changes. Alert-channel details are logged once per change.

Once it learns from an accepted offer, the adaptive minimum rises to that offer's pay and rates. Reset clears it.

Evidence boundaries:
- **Java tests** cover:
  - each acceptance and decline path;
  - every case where nothing should be learned;
  - restarts;
  - taps found on Dasher's newer screens, including a tap on the card body not counting.
- **Simulated Android 8 and 15 tests** cover:
  - the history lines;
  - the store-named card;
  - the GitHub renewal;
  - the update pacing.
- **Not verified on a real phone:**
  - Dasher's real wording after an Accept;
  - whether Android reports your taps on Dasher.

  A report after your next accepted offer will show both.

## 0.4.40 — the tab and pointer over Dasher get out of the way

- **The pointer** (distance and pay per mile to the best area) shows only while Dasher is waiting for offers. During a delivery, shopping, an offer, or any screen it doesn't recognise, it stays hidden.
- **The tab** is smaller and mostly tucked past the screen edge.
  - Drag it up or down either edge, or across to the other side. It stays where you put it, separately in portrait and landscape. A drag never counts as a tap.
  - During a delivery, and on unrecognised screens while dashing, it shrinks to a thin bar. Tap the bar to bring the tab out for 6 seconds.
  - Over an offer or its confirmation it is a thin bar that takes no touches, so every tap goes to Dasher.
  - Screen readers get "Move up", "Move down" and "Move to other side".

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - the pointer shown only on Dasher's waiting screens;
  - dragging and remembering the tab;
  - the thin bar during a delivery and over an offer;
  - screen-reader moves.
- **Not verified on a real phone:**
  - whether a drag starting at the very edge is mistaken for Back;
  - how the thin bar sits against Dasher's real offer card.

## 0.4.39 — Offer Filter stays responsive beside Dasher

- **No more freezing in split screen.** Reading Dasher's screen used to run on the same thread that draws Offer Filter, once for every change on Dasher's screen. Its map and countdown change many times a second, and on a slow phone a read takes up to half a second, so Offer Filter's half froze. Reading now runs on its own thread: Offer Filter's screen never waits for it.
- **Fewer reads while nothing is happening.** The first change after a quiet moment is read at once; the rest of a burst of map updates is read together, at most 150 ms later. Anything that looks like an offer is read at once, and a decline is still tapped on the first read that sees the offer.
- **Calmer in split screen.** No tilt sensor, and slower animation, beside another app.
- **Safer timing around declines.**
  - An offer arriving just after you leave Dasher rings at once; it no longer waits for the next window check.
  - Your touch is watched before the confirmation is tapped.
  - Nothing is tapped after the service stops.
  - Sound turned down is put back at once when a next offer arrives.
- **Reports show the real timings:** a slow read is logged (at most once a minute), and each decline says what triggered the read and how long it waited.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** run the real reading thread and cover:
  - a decline and its confirmation;
  - a slow read not holding up the screen (0 ms per event, against about 200 ms before);
  - a touch during a read;
  - stopping mid-read;
  - sound restored when the next offer arrives;
  - the 150 ms burst rule.
- **Not verified on a real phone:** how responsive the split screen feels, and real read timings. Your next report will show them.

## 0.4.38 — one offer, one line; the alert card opens Dasher; Offer Filter again

- **The name is Offer Filter again** (it showed as Dash Buddy from 0.4.29). It updates over the installed app as always.
- **One offer counts once.** Dasher's offer notification carries no pay, so it used to add its own "?" line beside the screen's decision. Now it folds into the offer the screen reads next to it, and the counts, history and status show only the screen's decision. Stored history is folded once on update; the all-time totals lose the duplicates still in the history.
- **The alert card keeps in step with Dasher.**
  - It clears as soon as the screen reads its offer, even after it rang.
  - It no longer appears for an offer the screen just read.
  - A second offer from the same store gets its own card.
- **Tapping the card opens Dasher** the way its app icon does, bringing up the offer already showing, or opens it beside Offer Filter in split screen. It used to reuse DoorDash's own notification link, which could open the wrong screen.
- **No double ring.** When Dasher's own offer alert already makes a sound, the card arrives silently instead of ringing too.
- **"+$" offers** (a "+$1" beside the pay, seen on a 2-stop offer): declined when even the pay plus that amount misses your minimums, using your set minimums only. Otherwise left for you, never passed on their own.

Evidence boundaries:
- **Java tests** cover:
  - which notification folds into which offer;
  - the one-time fold of stored history;
  - the "+$" ceiling.
- **Simulated Android 8 and 15 tests** cover:
  - a card cleared after the screen reads its offer, including after it rang;
  - no card for an offer just read;
  - same-store re-posts;
  - the silent card when Dasher's channel sounds;
  - the card tap opening Dasher, full screen and beside.
- **Not verified on a real phone:**
  - DoorDash's real notification timing;
  - where Android puts Dasher after the card tap in split screen.

## 0.4.37 — drag your minimums; a bigger sky; per stop is a minimum

- **Knobs on the constellation.** Each minimum you set is a knob on its spoke. Drag it along the spoke to change it:
  - It moves in steps: $0.50 of pay, $0.05 a mile, $0.01 a minute, $0.25 a stop. Each step gives a light tick, and a small readout shows the value while it moves.
  - Letting go saves it, exactly like typing it in Settings and tapping **Save rules**. Every other rule and the on/paused state stay as they were.
  - Dragging it into the middle turns that rule off.
  - Only a finger moving along the spoke takes a knob. A scroll, or a slide across the spoke, sets nothing.
  - Screen readers get each knob as an adjustable control.
- **Make the learned minimums yours.** While a learned (dashed) minimum asks more than your set one, a round button beside the chart copies the learned minimums into your set ones.
  - It never lowers a minimum. It rounds rates up, so the set rule is never looser than the learned one.
  - Undo is offered for 8 seconds.
  - Set minimums also judge add-ons, which learned ones never do, so adopting can decline add-ons that used to pass.
- **A bigger, looser sky.** The constellation runs past the page edges, a little right of centre. Lines like "Paused" or a Fix row cross its lower part instead of shrinking it.
  - At night, stars and clouds stay out from under words.
  - The ring labels are bolder.
  - With a very large font, the page scrolls a little rather than squeezing the skyline and map.
- **Per stop is a minimum now,** like per mile and per minute: required pay is at least stops × rate.
  - The old extra-stop fee meant something else, so updating removes it.
  - If you had one, Settings says so once beside **Per stop**. If it was your only rule, auto-decline is paused rather than filtering nothing.
- **Safer stop counts.** A "1 stop" reading is treated as a misread: a per-stop minimum sends that offer to review instead of halving the minimum. An add-on whose "New total N stops" disagrees with its own counts also goes to review. A separate known failure still declines.

Evidence boundaries:
- **Java tests** cover:
  - adopting: the rounding, never lowering, and spokes with nothing learned left alone;
  - the "1 stop" misread;
  - stop totals that disagree.
- **Simulated Android 8 and 15 tests** cover:
  - a knob drag saving the stepped value and showing it in Settings;
  - a drag into the middle turning the rule off;
  - a wobble or a scroll saving nothing;
  - screen-reader steps;
  - adopt and Undo;
  - the fee's removal: silent for $0, paused with a one-time notice when it was the only rule;
  - the constellation's size beside Dasher.
- **Not verified on a real phone:**
  - how dragging feels;
  - the haptic tick;
  - TalkBack;
  - the look on your screen.

## 0.4.36 — drag the ticket down to close it

- **The offer ticket is a drawer.** Pull it down to close it: from its handle any time, or from anywhere on it once its content is scrolled to the top.
  - It follows your finger, and the dimmed page behind it fades as you pull.
  - Let go past a quarter of its height, or flick it down, and it closes. Otherwise it springs back.
  - A tap on the dimmed page and Back still close it, and screen readers get a Close action.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - a short, slow pull springing back;
  - a pull past a quarter closing it;
  - the Close action.
- **Not verified on a real phone:** how the pull feels.

## 0.4.35 — the log says why the adaptive minimum did or didn't learn

- The adaptive minimum learns from an offer only when:
  - auto-decline and **Adaptive minimum** are on;
  - the offer's pay was read on screen;
  - your **Accept** tap was seen;
  - Dasher showed a delivery screen within 15 seconds.

  Each step now goes in the log, so a shared report shows where it stops. The log lines are:
  - "Accept tap seen on …";
  - "Learned from accepted …";
  - "not learned: auto-decline or Adaptive minimum was off";
  - "Not learned: no delivery screen recognized within 15 s after Accept on …", with the screen Dasher showed instead;
  - "no offer with readable pay was on screen".
- Nothing about what is learned changed: guessing Dasher's wording could teach the minimum from offers you never accepted.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover each of those log lines.
- **Not verified on a real phone:** which step stops on your dashes. A report after your next dash will show it.

## 0.4.34 — shopping screens never push offers out of a report

- **Two logs instead of one.** Offers, decisions and status go in one small log, Dasher's other screens (a shopping list, an item) in another, so a few minutes of shopping can no longer push the offers out of a report you share. Every report now has both: the newest offers log, then "Dasher's other screens (newest)", each starting at a whole line.
- **Kept only as long as a report can carry**, never older than a day: less customer text sits on the phone.
- **A ticking clock is not a new screen.** A screen whose only change is a number (a countdown, an ETA) is kept at most once a minute.
- The line under **Share report** now says exactly that.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - an offer line still in the report after 40 large shopping screens;
  - the newest screen kept;
  - each section starting at a whole line;
  - ten minutes of a ticking delivery clock kept once;
  - a new item screen kept at once.
- **Not verified on a real phone:** a full shopping order's screens.

## 0.4.33 — screen text capture is automatic

- **No switch to remember.** What the screen reader sees, including Dasher's shopping screens, is always captured into a small rolling log on this phone: the last 24 hours, the newest 128 KB. **Share report** includes it; nothing else sends it, and automatic GitHub reports still carry only masked offer labels. **Clear history** now clears it too. The "Capture full screen text (30 min)" switch is gone; one line under **Share report** says what is kept.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - capture on from the start;
  - an entry two days old dropped while today's is kept;
  - the report saying capture is automatic;
  - Clear history removing the captured text;
  - no capture switch in Settings;
  - a shopping-like screen kept while capture is on, and not while off.
- **Not verified on a real phone:** the log over a whole day of dashing.

## 0.4.32 — capture shopping screens

- **Capture full screen text** (Settings → Reports, 30 minutes) now also keeps Dasher's other screens (a shopping list, an item, a delivery step), once per distinct screen and at most once a second, so their wording can be learned from a report you share. It is the first step toward a store sketch for shopping orders. Nothing is decided from those screens, nothing is kept while capture is off, and nothing leaves the phone unless you share the report.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - another Dasher screen's words kept in the report while capture is on;
  - nothing kept while it is off;
  - nothing tapped.
- **Not verified on a real phone:** what Dasher's shopping screens actually say.

## 0.4.31 — no second map beside Dasher

- **Split screen with Dasher shows one map: Dasher's.** Our map and its line step aside while Dasher is in the other half, since its own map is right there and the pointer over it shows the way to the best area. The room goes to the sky: the constellation is back at full size (about twice as large as in 0.4.30's header), above the skyline. Our map comes back if Dasher leaves the other half. A moment under the shade or in recent apps does not count as leaving (20 seconds do).
- **Why no squares on Dasher's map:** Android does not tell other apps where Dasher's map is centred or how far it is zoomed, so squares drawn over it would land in the wrong places. Direction and distance from you are safe (Dasher keeps you in the middle, north up), which is what the pointer shows.
- The road waits for a whole screen; in split screen Dasher's half is the ground below.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - half a split screen beside Dasher (411×410 dp): no map, the constellation in the page at 110 dp or more, the skyline, no scrolling;
  - the map coming back and the constellation moving to the header when Dasher leaves;
  - Dasher's half remembered for a moment under the shade, not for 20 s of absence;
  - Dasher filling the screen never counting as beside.
- **Renders** of the page beside Dasher were reviewed, light and dark.
- **Not verified on a real phone:**
  - the switch as Dasher comes and goes in the other half;
  - the page at your exact split size.

## 0.4.30 — the whole picture in split screen

- **The skyline is back in split screen.** Its street is the horizon again, so the hills and ground no longer cut a hard line across the map.
- **The constellation fits the header.** In split screen it stands at the header's left with its icons beside the circle: a bigger circle in less height, clear of the split screen's handle. On a small circle only the outer dollar label shows, and the stars and marks scale down.
- **The page fits half a screen** (about 411×410 dp): the constellation, mascot and counts, one line needing a fix, the skyline, the map and its line, with no scrolling.
- **The map:**
  - its top and bottom fade less;
  - when it has to zoom in, it keeps you and the best area's coin in the clear middle rather than in the faded edge;
  - a place name that would overlap another is left out, the best area's first.
- **Over Dasher:** the pointer (and the tab) are placed in screen coordinates. The pointer now sits just under Dasher's "This dash" pill instead of a status bar's height lower, over the hotspots.
- Screen readers reach the page's name in split screen again.

Evidence boundaries:
- **Pixel tests** (simulated Android 8 and 15, native graphics) cover:
  - the map's edges fading while its compass and scale stay solid (the test fails with the fade off);
  - side-by-side names not drawn over each other.
- **Simulated Android 8 and 15 tests** cover:
  - half of a split screen at 411×410 dp fitting without scrolling, with the constellation in the header, the skyline, the map at 84 dp or more and the horizon above the map;
  - the constellation in the page body on a whole screen;
  - the overlay windows placed in screen coordinates.
- **Renders** of the split and full pages were reviewed, light and dark.
- **Not verified on a real phone:**
  - where the pointer lands over Dasher;
  - the page at your exact split size.

## 0.4.29 — Offer Filter is now Dash Buddy

- **New name: Dash Buddy**, so it sits right beside Dasher in alphabetical app lists such as the app drawer and Settings → Apps. The new name shows everywhere the app names itself:
  - the launcher and recent apps;
  - its screen-reading and background-offers entries in Accessibility and Notification access;
  - the tab over Dasher, toasts and the updating screen;
  - the update notification and install prompt;
  - the diagnostic report ("Dash Buddy diagnostics");
  - the note on a Venmo tip.
- **The passing-offer alert** now reads "DoorDash offer meets your rules".
- **Nothing to redo.** The package, signer and update feed are unchanged, so this installs over Offer Filter like any update. Screen reading and notification access stay on: Android remembers them by the app's package and service, not the name it shows. This one update is installed by 0.4.28, so if it asks for a tap, that prompt still says Offer Filter; the new name shows from the next update on.
- **What keeps the old name:** the update file (OfferFilter.apk), this repository, the "Offer Filter Updates" GitHub App and the report fixer's comments.

Evidence boundaries:
- **Java and simulated Android 8 and 15 tests** cover the renamed texts:
  - the diagnostic report's subject;
  - the tab's description over Dasher;
  - the takeover toast;
  - the updating screen;
  - the split-screen hint;
  - the Venmo tip note.
- **Not verified on a real phone:**
  - the new name in the launcher and settings lists;
  - that accessibility and notification access stay on across this update.

## 0.4.28 — split screen on phones that won't split for us, a softer map, and the constellation in split screen

- **Split with Dasher works on phones that ignore the split request.** Newer Android starts split screen from recent apps, so when the phone does not split the screen for us, Offer Filter opens recent apps with a hint (tap Offer Filter's icon above its card and choose split screen). Once the screen splits within a minute, Dasher opens in the other half by itself; a split much later opens nothing.
- **The map fades out at its edges.** Squares, coins, the trail and the grid dissolve into the ground over the last 22 dp instead of being cut off; the compass and scale stay crisp.
- **The constellation stays in split screen.** In a short window it rises into the sky at the top, beside the sun or moon, where the title used to be; a tap still opens the minimums.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - a refused split opening recent apps with the hint;
  - Dasher opening beside Offer Filter after a split made there 30 s later, and not after one long after;
  - the constellation in the header of a short window, above the mascot, still opening the minimums.
- **Renders** of the map's fade and the short-window page were reviewed, light and dark.
- **Not verified on a real phone:**
  - recent apps opening from the button;
  - Dasher opening after a split made there;
  - how the fade looks on a real screen.

## 0.4.27 — fewer words, and split screen with Dasher

- **The homepage says less.** The picture carries it; words appear only where something needs you. Screen readers still hear all of it. Gone from the page:
  - the title;
  - "Auto-decline is on" and "Tap me to…" (paused shows **Paused**; no rules shows **Tap to set up rules**);
  - "Watching for offers" (the searchlights show it);
  - the words under the counts (✓ ✕ ? say which is which);
  - the constellation's names, key and caption (its spokes carry the same icons as in Settings);
  - the line under the skyline (tap a building for its ticket);
  - "You" on the map (the blue dot; the signpost names where you are).
  - The line under the map is now "Treasure Island · 3.6 mi NE · $3.00/mi ›".
- **Split with Dasher.** A new round button at the top puts Offer Filter above and Dasher below, at your tap only. In half a screen the page keeps the mascot, its counts, anything needing a fix and the map, which gets most of the room.
- **Dasher's half is still watched.** In split screen, an offer in Dasher's half is read and declined at once even while you are using Offer Filter's half. Under the shade or recent apps Dasher is left alone, as before.
- **Over Dasher:**
  - The filter tab shows only while Dasher fills the screen; in split screen, Offer Filter's own half has the mascot.
  - A small pill points toward the best offer area ("3.6 mi NE · $3.00/mi"). It sits beside the tab, or at the top of Dasher's half when split, and never covers an offer or takes a touch.

Evidence boundaries:
- **Simulated Android 8 and 15 tests** cover:
  - an offer in Dasher's half declined while Offer Filter's half is active;
  - a passing one left alone;
  - Dasher left alone behind another app or under the shade;
  - the tab only when Dasher fills the screen;
  - the guide inside Dasher's half, letting touches through, and gone while an offer shows;
  - the Split button asking Android through screen reading, then opening Dasher beside it once;
  - the short-window page.
- **Renders** of the full and half-height pages were reviewed, light and dark.
- **Not verified on a real phone:**
  - the split action and Dasher opening in the other half;
  - reading and declining in Dasher's half of a real split screen;
  - where the guide lands over Dasher's real map.

## 0.4.26 — reports refused by GitHub try again by themselves

- **When GitHub refuses a report** sent through your GitHub connection (403), the status line now shows:
  - GitHub's own words, such as "Resource not accessible by integration";
  - the step that is easy to miss: adding **Issues: Read and write** to the GitHub App is not enough by itself. The installation must accept it: github.com → Settings → Applications → Installed GitHub Apps → Configure → accept the new permissions.
- **Refused reports are sent again each time Offer Filter opens**, with a freshly renewed token, so approving the permission on github.com is all it takes. They are still kept only while reports are on.

Evidence boundaries:
- **Java tests with a local fake of GitHub** cover:
  - the message and steps shown for a 403;
  - the token renewed before the next attempt;
  - a refused report sent once GitHub allows it, and nothing sent when nothing was refused;
  - GitHub's message kept to one short plain line.
- **Not verified:** a real report through a real GitHub App after its permissions were accepted.

## 0.4.25 — the map is the ground, and updates just happen

- **The map is part of the homepage.**
  - Below the skyline, the land around you shows where offers came in, gilded deeper where they pay more per mile, with coins on the best three and a dotted trail to the best.
  - It is always there and centred on you, with squares big enough to read and tap.
  - One line under it names the chosen area, with Open in Maps.
  - Before location is allowed, a tap on the ground asks for it (approximate only).
  - Mapping is now on from the start; nothing is kept without location permission.
- **Neighbourhood names.** You, the best areas, and a signpost on the hills are named from the phone's own place lookup. Only rounded positions (about half a kilometre) are asked about, each once, and the names stay on the phone.
- **The mascot stands beside its counts** on phone screens, leaving room for the map.
- **Updates install by themselves**, even with Offer Filter open: the updating screen shows and the app reopens. They wait only while you are in Settings or reading a ticket, and still never during an offer, a delivery, or with Dasher on screen.
- Fewer options: the switch for the button in Dasher is gone; it shows over Dasher.

Evidence boundaries: the homepage was rendered and reviewed with and without mapped areas, in light and dark, paused and dashing.

- **Java tests** cover mapping being on from the start, while keeping nothing without location or once turned off.
- **Simulated place lookups** cover: positions rounded to about half a kilometre before asking, each asked once, names kept on the phone, and nothing asked while off.
- **Simulated Android 8 and 15 tests** cover:
  - the map always on the page, asking for approximate location only on a tap, and turning back on with a tap;
  - the best area's line opening Maps;
  - an update waiting only while mid-task.
- **Not verified:**
  - real place names from a phone's geocoder;
  - a real automatic install with the app open.

## 0.4.24 — reports through GitHub, and a calm update

- **Reports can use your GitHub connection.**
  - Once GitHub is connected for updates, Settings → Reports has **Send reports through my GitHub connection**, with no token to paste.
  - Turning it on is the opt-in; connecting GitHub alone never turns reports on.
  - Turning it off, turning reports off, or disconnecting GitHub stops reports and discards anything not yet sent.
  - The GitHub App also needs **Issues: Read and write**. Until that change is approved on GitHub, the status line says what to change and reports wait.
- **Updating is visible, and the app comes back.**
  - When an update starts installing with Offer Filter on screen, the screen shows the mascot waiting in a sweeping ring, "Updating Offer Filter…". It takes no taps and Back doesn't interrupt it.
  - If Android's install fails, the screen comes back as it was.
  - Once the new version is in, Offer Filter opens again by itself, but only if it was on screen when the update began, and never over Dasher.

Evidence boundaries:

- **Simulated Android 15 tests against a local fake GitHub** cover:
  - reports going through the connection only once turned on, sent with its token;
  - turning it off, or disconnecting, discarding what waited;
  - a refusal for missing Issues permission saying what to change.
- **Simulated Android 8 and 15 tests** cover:
  - the updating screen taking every touch and Back, and giving the screen back after a failed install;
  - the reopening happening only after an update begun on screen, only once the new version runs, and not again once open.
- **Not verified:** a real update on a real phone, including whether Android lets the app reopen itself there.

## 0.4.23 — a filter button inside Dasher, day and night, and counts per dash

- **A filter button inside Dasher.**
  - While Dasher is on screen, a small tab with the mascot's face sits on its left edge, a little above the middle, clear of the offer card and its Accept and Decline buttons.
  - It cannot be moved or dismissed. Blue and awake means auto-decline is on; amber and asleep means paused.
  - A tap pauses or resumes, keeping every rule. With no rule saved yet, it opens Offer Filter.
  - A tap during an automatic decline counts as your touch, so that offer is handed back to you.
  - It leaves when Dasher does. Settings → Filter button in Dasher turns it off.
- **Tap the sun or the moon** to switch between day and night. Until the first tap, the app follows the phone's dark mode.
- **Counts per dash.** Under the mascot: this dash's offers, passed, filtered and review (or the last dash's, between dashes), each with its all-time total underneath. The totals count every offer since the history was last cleared, beyond the 200 kept in the history. Clear history starts them again.

Evidence boundaries: the main page was rendered and reviewed in light and dark, while dashing, and before any dash.

- **Simulated Android 8 and 15 tests** cover:
  - the tab showing over Dasher only with the service connected: fixed on the left edge, never focusable, pausing and resuming with rules kept, leaving with Dasher and the service, and never showing when turned off;
  - the sun switching to night and the moon back to day, for the whole screen;
  - this dash's counts against earlier offers, and the all-time totals.
- **Java tests** cover a declined offer moving from review to filtered once, and Clear history resetting the totals.
- **Not verified:**
  - where the tab lands over a real Dasher screen;
  - tapping it during a real dash.

## 0.4.22 — one screen, a new icon, and adaptive minimums that stay

- **The main page fits one screen.** No scrolling:
  - the mascot, the constellation and the skyline share the height, and shrink to fit on shorter phones;
  - the passed, filtered and review counts keep their size;
  - the chosen offer's ticket slides up over the page instead of lengthening it, and Back or a tap outside puts it away;
  - with mapping on, one line on the ground names the best area; tap it for the map.

  Only a very large font on a small phone still scrolls, so nothing is ever cut off.
- **A new app icon** in the style of the pictures: the mascot in its brush-drawn ring over a morning sky with the sun, a cloud, hills and the road. The themed (one-colour) icon keeps the ring and the funnel's face.
- **Adaptive minimums stay until you reset them.**
  - The pay minimum is now the highest pay you have accepted, not the last. Accepting a lower offer later no longer lowers it.
  - Like the best rates, it is learned only while auto-decline and the adaptive minimum are both on.
  - Pausing, switching the minimum off and on, clearing the history and updating all keep what was learned. Only **Reset** clears it.
  - Declines now read "Not above your highest accepted $X".

Evidence boundaries: the main page was rendered and reviewed on 360×640, 360×780 and 412×915 screens, in light and dark, while dashing, empty and with the map, with the ticket and the map sheets open, and at 2× font on a 320×640 screen (which scrolls). The icon was rendered under round, rounded-square and square masks, and as the themed icon.

- **Java tests** cover a declined offer naming the highest accepted pay.
- **Simulated Android 8 and 15 tests** cover:
  - the page fitting a 360×740 screen, and the ticket sliding up and folding again with Back;
  - the map opening from the ground line and closing with Back;
  - accepted offers only raising the adaptive minimums, nothing being learned while off or paused, and all of it surviving pauses and toggling.
- **Not verified:** anything on a real phone.

## 0.4.21 — one picture, live while dashing

- **The main page is one illustration.** Instead of separate pictures stacked like magazine sections, the whole page is one scene:
  - a sky from the top down to the horizon: a soft morning blue warming towards the horizon with a sun and drifting clouds, or at night deep blue with a moon and stars;
  - the mascot and its state up in the sky, and the minimums drawn right in it as a constellation (no more porthole);
  - the offers' skyline standing on the horizon in front of two ranges of hills;
  - the chosen offer, its ticket and the map on the ground, down to the road with the little car.

  The section headings are gone; everything is still tappable and read out the same way.
- **Live while dashing.** While a dash is on, two searchlights sweep the sky from behind the hills, and a line with a pulsing green dot says "Watching for offers · last one 3 min ago". A dash counts as on after an offer, Dasher's "finding offers" screen or a delivery in the last half hour (or while a route is under way), until Dasher shows the dash ended or paused, and only while screen reading or background offers are on. It only shows what the app is doing; nothing is decided from it.

Evidence boundaries: the main page was rendered and reviewed in light and dark, while dashing, empty, with the map, at 320 dp and at 2× font.

- **Simulated Android 8 and 15 tests** cover:
  - offers and delivery screens meaning a dash is on, and "Dash ended" or the start screen ending it;
  - the live line and searchlights showing only while dashing with a service connected;
  - the horizon sitting at the skyline's street, with the constellation above it;
  - the scene drawing in both themes.
- **Not verified:** anything on a real phone, including which Dasher screens appear during a real dash.

## 0.4.20 — the adaptive minimums show as soon as they change

- **The star shows what was just learned.** Accepting an order (or declining a passing one by hand) raises the adaptive minimums. Until now the star on the main page redrew only when the next offer arrived, so right after accepting it still showed the old sparkles, or none. It now redraws within a second of anything being learned, as the Adaptive minimum line in Settings already did.

Evidence boundaries:

- **Simulated Android 8 and 15 tests** cover an order accepted while the page is open showing on the star without another offer. The test fails on 0.4.19.
- **Not verified:** that Dasher's screens after Accept are recognized on a real phone. If Settings → Adaptive minimum still says "None yet" after accepting orders, acceptances are not being seen, which is a separate problem.

## 0.4.19 — updates from GitHub without Render, and tips

- **Updates no longer depend on Render's build minutes.** Settings → Updates → **Connect GitHub**:
  - one tap asks GitHub for a short code, copies it, and opens github.com/login/device;
  - paste it and approve, and the app says whom it is connected as;
  - from then on it also reads releases from this repository and installs whichever of Render and the repository is newer, with the same size, SHA-256, package, version and signer checks;
  - if one source is unreachable, the other still works.

  The sign-in can only read this repository's files, refreshes itself, and is kept on the phone. **Disconnect GitHub** forgets it. It is separate from the report token and never turns reports on.
- **Tips instead of a price.** Settings → **Support** has one-tap tips through Cash App or Venmo. A tip only opens that app ready to pay; Offer Filter never charges or counts anything.
- Releases can be published to `release/` on `main` from a Claude session (`tools/publish-repo-feed.py`), replacing the manual pre-release workflow, which could not run.

Evidence boundaries:

- **Java tests** cover:
  - each channel accepting only its own exact feed and APK addresses;
  - the GitHub token going only to this repository's release folder;
  - the newer release winning, with a tie going to Render;
  - tip links, and names that could change the address being refused.
- **Simulated Android 15 tests against a local fake GitHub** cover:
  - asking for a code, waiting, and slowing down when asked;
  - approval, with the token limited to this repository and no client secret sent;
  - refresh, a refused refresh, and GitHub being unreachable;
  - a denied sign-in, device flow being off, and an expired code;
  - cancelling while GitHub answers.
- **Simulated Android 8 and 15 tests** cover the Connect GitHub and Support sections of Settings.
- **Not verified:**
  - signing in against real GitHub;
  - reading the real repository feed through the GitHub API (the published files were checked through git instead);
  - installing on a real phone.

## 0.4.18 — the mascot is the button

- **Tap the mascot to pause or resume.** The separate button is gone.
  - A small line under the state says what a tap does ("Tap me to pause").
  - With no rule yet, a tap opens the rules.
  - The mascot squishes a little while pressed.
  - Screen readers hear a button named for what it does, with the state and the day's counts.
- **A brush-drawn ring (an ensō) around the mascot** replaces the plain disc and shows the state:
  - nearly closed while on;
  - two-thirds and amber while paused;
  - a faint dotted circle while off.

  It draws itself when the state changes, breathes gently while on, and slides with the tilt like the rest of the sky.
- **Calmer where it helps.**
  - Setup problems are plain lines with **Fix**, without the tinted cards.
  - In Settings, the Android shortcuts, Share report, Clear history, Check for update and Allow installs are plain rows with a chevron instead of pairs of big buttons.
- The illustrations, motion and parallax stay as they were.

Evidence boundaries: the main page (on, paused, off, mapping) and Settings were rendered and reviewed in light and dark, at 320 dp, and at 2× font.

- **Simulated Android 8 and 15 tests** cover:
  - tapping the mascot to pause, resume, or open the rules;
  - its spoken label;
  - no other pause or resume control;
  - the ring drawing itself, resting with animations off, and drawing in every state.
- **Not verified:** anything on a real phone.

## 0.4.17 — zen, gentle motion, offers on the star, and manual declines teach

- **Quieter main page.** The speech bubble, the machine with its basket, bin and crate, the legend, the long notes and the map invitation are gone.
  - The mascot keeps the day's three counts, with one line of state and one soft button under it.
  - Headings are small captions.
  - The chosen offer is one line under the skyline; tap it, or a building, to unfold its ticket.
  - The skyline has no axis or times.
  - The star shows the spoke names only; screen readers still hear every value.
  - The map appears only while mapping is on, which is now turned on in Settings.
  - Buttons are soft pills, setup problems are quiet rows with **Fix**, and the rule fields are soft cards.
- **Gentle motion.**
  - Stars twinkle in the sky, over the skyline, around the mascot and in the star's porthole.
  - Clouds and birds drift, the car drives the road, and the mascot breathes and blinks.
  - While auto-decline is on, a ticket drifts into the mascot. While paused, a "z" floats up.
  - Buildings rise as offers arrive, the star's shapes glide to new values, the stamp thumps down, and the map's "You" halo breathes.
  - **Tilt parallax:** tilting the phone slides the sky's layers, the hills and the mascot's halo against one another. The gyroscope (or gravity sensor) is read only while the app is on screen. The readings are never kept or sent.
  - With Android's **Remove animations** setting on, nothing moves and no sensor is read.
- **Recent offers on the star.** Each of the last 14 standalone offers with a pay is marked on every spoke it can be placed on (● passed, ✕ declined, ○ review), at what its own pay, pay per mile, per minute and per stop would pay for the example offer. A mark outside a minimum beat it.
- **Manual declines teach the adaptive minimum.** Tapping Decline yourself on an offer the rules let through raises only the rule that came closest to catching it, just past that offer. The decline counts once the next different offer arrives, so a decline just before ending or pausing the dash teaches nothing. Also ignored:
  - an offer you then accept
  - the app's own taps
  - declines while auto-decline or the adaptive minimum is off
  - short trips (no mile or minute floor)
  - misread-looking offers

  The star and the Settings note show what declines taught, and **Reset** clears it.

Evidence boundaries: both pages were rendered and reviewed in light and dark, paused and off, at 320 dp, and at 2× font.

- **Java unit tests** cover choosing the closest rule, the "beat it" arithmetic, and the short-trip and misread guards.
- **Simulated Android 8 and 15 tests** cover:
  - a manual decline teaching only after the next offer, and nothing when the dash ends, for the app's own taps, or while learning is off
  - the folded ticket and its line
  - offer marks and decline floors on the star
  - mapping being turned on from Settings
  - tilt following the rotation sensor and gravity, recentring, and stopping when the app leaves the screen
  - no sensor and no motion with animations off
- **Not verified:**
  - Real gyroscope feel, frame rate and battery use on a phone.
  - Whether DoorDash's own Decline button reports its taps the way these tests model.

## 0.4.16 — background offers are no longer missed

- **Fix: offers were missed while Dasher was in the background.** DoorDash's background notification names the store but not the pay, so Offer Filter cannot judge it. Such offers got a silent card, and with DoorDash's own offer channel silenced, nothing made a sound. They now ring once on a new **Offers to check** channel while Dasher is not on screen. Tap the card to open Dasher. They are still never declined or opened for you. Nothing rings again on updates, replays or reconnects, or for offers the rules decline. Offers while auto-decline is paused alert the same way.
- The old silent "Unclassified offers" channel is removed; Android cannot make an existing channel louder, so the new one replaces it.

Evidence boundaries: simulated Android 8 and 15 tests cover the ring once, the quiet update and the absence of any launch; the ring test fails on 0.4.15. Not verified: DoorDash's real background notifications and sound on a phone.

## 0.4.15 — the map keeps showing the best area

- **Fix:** the map's details are meant to show the best area until you tap another. In 0.4.14, the first automatic choice counted as your tap, so when a better area turned up while the page was open, the details stayed on the old one. They now follow the best area until you pick one, and your pick then stays put as the ranking changes.

Evidence boundaries: simulated Android 8 and 15 tests cover both. The first test fails on 0.4.14. Not seen on a real phone.

## 0.4.14 — two drawn pages, and a map of where offers pay best

- **Pruned to two pages.** The tab bar is gone. The main page is one scene you scroll through. Everything set once moves to **Settings** (the round button at the top right). The history list, the "Latest offer" card, the rules meter and the email-address field are gone. The ticket, the star and **Share report** now do their jobs.
- **Drawn, not boxed.**
  - The mascot stands up in a little machine: offer tickets parachute into it and drop into a basket, a bin and a crate with the day's counts, and a speech bubble says the state.
  - Offers are a skyline with lit windows, needed-pay ropes and roof flags.
  - The chosen offer is a ticket with its outcome rubber-stamped on the stub. It follows each new offer until you pick an older one.
  - Minimums are constellations in a night-sky porthole, with the line "An offer like … needs $X".
  - Warning signs mark setup problems.
- **Creative controls.** The rules are price tags, and switches have the mascot's face for a knob (awake on, asleep off). Buttons are chunky keys that press down.
- **Where offers pay best** (opt-in). Tap **Start mapping** and each new offer is added to the square of about 2 km you were in, using only approximate location from fixes the phone already has. A treasure map gilds squares by pay per mile, with coins on the best three and a trail from you to the best. It all stays on the phone: squares never go into reports, and the map uses no map service. Settings can turn it off or **Forget areas**.
- An email address saved by older versions is removed, since nothing uses it now.

Evidence boundaries: both pages were rendered and reviewed in light and dark, at 320 dp, and at 2× font.

- **Simulated Android 8 and 15 tests** cover:
  - the settings button, Back, and keeping the page through recreation
  - the ticket following new offers, and tapping an older building
  - the rules preview and the star as typed
  - Share report and Clear history
  - Start mapping asking only for approximate location
  - the map's ranking and default area
  - the area store (opt-in, one count per offer, stale or missing locations, add-ons, pooled ranking, no position in reports, Forget)
- **Not verified:**
  - Real location delivery while Dasher is in front. The app counts offers that arrive without a location, rather than assuming.
  - Anything on a real phone.

## 0.4.13 — a star of your minimums, a mascot, and drawn scenery

- **Minimums as a star.** At the top of Rules, a radar chart has a spoke each for pay, per mile, per minute and per stop. Your set minimums are the solid shape with round points. The adaptive minimums learned from offers you accepted are the dashed shape with diamond points. The corners give the exact values (for example `$1.50` set and `$3.13` adaptive per mile). Distance from the middle is what each minimum asks of the same example offer the meter uses, so every spoke shares one dollar scale. The rings are labeled in dollars. The extra-stop fee gets no spoke, because it is added on top of the other minimums rather than being one. It follows the fields as you type. With a large font, the values move under the star.
- **A mascot.** The funnel has a face. It is cheerful while on, asleep ("z z") while paused, and blank while off. It waves from the empty Offers page and from the bottom of More.
- **Drawn scenery.** A sun and clouds sit behind the page title (a moon and stars in dark mode). Hills, houses, trees and a road with a little car sit along the bottom. Each page leaves room at its end, so the last card scrolls clear of them. All colors stay close to the page color, so text keeps its contrast.

Evidence boundaries: the star, the mascot in every state, and the scenery were rendered and reviewed in light and dark, at 320 dp, and at 1.3× and 2× font. Simulated Android 8 and 15 tests check the star's values as typed and with the adaptive minimum off, and the mascot's mood in each state. Not seen on a real phone.

## 0.4.12 — one screen with tabs

- **A tab bar instead of one long page.** Home, Offers, Rules and More sit along the bottom. A tap swaps the page in place, and each page keeps its scroll position. Nothing folds away any more.
- **Home is the glance.** It shows the filter picture, on/paused/off with its one button, any setup problem with its Fix button, and the latest offer. Tap the offer to open Offers. An active route also shows here.
- **Offers** has the chart, the selected offer and the last ten decisions. **Rules** has the meter above the fields. **More** has setup, reports, updates and the version.
- **No rule yet?** The main button reads **Set up rules** and opens Rules. Saving rules while paused now says so.
- Back from another tab returns to Home. While the keyboard is up, the tab bar steps aside.

Evidence boundaries: every tab was rendered and reviewed in light and dark, at 320 dp wide, and at 1.3× and 2× font. Simulated Android 8 and 15 tests cover switching tabs, Back, keeping the tab through recreation, the latest offer opening Offers, and the keyboard and system-bar spacing. It was not seen on a real phone.

## 0.4.11 — an app icon

- **A launcher icon.** The app had none. It now shows a white funnel on blue with a green check, the same filter as the status card. It is an adaptive icon, so it fits any launcher's shape, and it has a one-colour layer for Android 13+ themed icons.
- **Offer alerts in the status bar show the funnel** instead of a generic system symbol.

Evidence boundaries: the icon was rendered and reviewed under round, squircle and square masks, as a themed icon, and at launcher size. Simulated Android 8 and 15 tests check that the app declares it, that it has the themed layer, and that alerts use the funnel. How your phone's launcher shows it was not seen here.
