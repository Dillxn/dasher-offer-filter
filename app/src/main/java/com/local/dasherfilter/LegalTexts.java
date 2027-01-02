package com.local.dasherfilter;

/**
 * The terms of use, the privacy text and the licence, bundled so the app shows them with no connection: TERMS.md,
 * PRIVACY.md and LICENSE word for word (LegalTextsTest holds them to the files), with the app's name filled in from
 * {@link AppName}. Written by tools/legal_texts.py from the files: edit the files and run it, never this.
 */
final class LegalTexts {
    /** One of the texts: its short title (the page's header and the link to it) and the file it comes from. */
    enum Doc {
        TERMS("Terms of use", "TERMS.md", TERMS_TEXT),
        PRIVACY("Privacy", "PRIVACY.md", PRIVACY_TEXT),
        LICENSE("License", "LICENSE", LICENSE_TEXT);

        final String title;
        final String file;
        private final String text;

        Doc(String title, String file, String text) {
            this.title = title;
            this.file = file;
            this.text = text;
        }

        /** The text as the file has it, the app's name filled in. */
        String text() {
            return text.replace("{app}", AppName.NAME);
        }

        /** The text an intent names, or the terms for a name that is none of them. */
        static Doc named(String name) {
            for (Doc doc : values()) if (doc.name().equals(name)) return doc;
            return TERMS;
        }
    }

    private static final String TERMS_TEXT = """
            # {app} terms of use

            Beta terms, effective 2 January 2027 · for {app} 0.8.16

            ## What {app} is

            {app} is independent software for Android phones. It is not made, endorsed, sponsored or supported by \
            DoorDash, Inc. DoorDash and Dasher are trademarks of DoorDash, Inc., named here only to say which app \
            {app} works with.

            {app} is beta software: it is still being tested, it changes often, and it can fail in ways no one has \
            found yet. These terms change with it (see Changes).

            By tapping I understand and accept on the app's first screen, you confirm that you understand the \
            acceptance-rate risk below, choose to use {app} at your own risk, and accept these terms. If you do not \
            accept them, do not use the app: tap Not now, turn off its screen reading and notification access, or \
            uninstall it.

            ## Acceptance-rate risk

            Automatic declines may dramatically lower your DoorDash acceptance rate. This can affect DoorDash \
            programs that depend on it. You must acknowledge this risk before filtering begins, including after an \
            update that changes the notice. Continuing is your choice, at your own risk; the app makes no promise \
            to preserve your acceptance rate. Autopilot's default goal, pay first, does not try to keep your \
            acceptance rate up. An acceptance-rate goal you choose instead is a best effort, not a promise: \
            Autopilot cannot accept offers for you, and your acceptance rate rises only when you accept offers. \
            Reach Platinum (from 0.6.60) aims for the acceptance rate the app works out from the numbers on \
            Dasher's Ratings page, plus 2 points; that working-out is an estimate of how DoorDash scores ratings, \
            which DoorDash can change at any time, and it never promises a tier. Before 0.6.62, an offer you \
            accepted or declined yourself could also hold Autopilot's bar above what the goal allowed for the next \
            24 offers; from 0.6.62 the bar is never above your minimums, and from 0.6.64 it drops only for an \
            acceptance-rate goal or when you accept an offer below 100% (your minimums, or from 0.6.68 your best \
            accept).

            ## What it does

            - Customer delivery messages (from 0.6.71) are optional and start off in Settings. If you turn them on, \
            during an active delivery the app uses fixed on-device templates (no AI or language model) to suggest a \
            customized greeting, store-wait update, on-the-way update or drop-off message using the customer's \
            first name, food-matched emojis, delivery cues (such as leave at door, stacked stops, live ETA or late \
            night), and—from 0.6.81, when precise location is allowed—your phone's GPS position relative to the \
            pickup store and customer drop-off destination. Each prompt shows your relative GPS status (such as at \
            pickup, distance to drop-off or GPS off) and uses that position to avoid premature drop-off messages \
            before you leave the store or reach the customer. Nothing is sent automatically: you approve every \
            message by tapping Send on the prompt, after which the app opens Dasher's customer chat, pastes that \
            exact text (from 0.6.82, through Android's clipboard, which it clears right after), taps Send and steps \
            back to your delivery screen; if the send had to leave Dasher's in-app directions to reach the chat, it \
            taps Directions to bring them back (from 0.6.83), again if Dasher drops back to the delivery screen \
            (from 0.6.84). Skip leaves a message unsent (from 0.6.84, Skip replaced the prompt's Swap and Copy \
            buttons). From 0.6.85 the app pastes and sends only in a chat whose own title names the customer the \
            message was written for (and their last initial, when the delivery screen shows one), read twice from \
            the chat's own part of the screen, never from the delivery screen behind it, and only in a chat that \
            names no one else. From 0.7.61 the name must also be in the title as Send is tapped, and a title that \
            says only "Customer" or "Your Customer" never passes. A chat that names someone else, or one that shows \
            no name, a delivery whose customer name it cannot read, or a delivery whose customer changed after the \
            prompt was written stops the send with nothing sent. From 0.6.85 no prompt shows while Dasher shows \
            turn-by-turn navigation; one due meanwhile waits for the next delivery screen. These checks go by the \
            names Dasher shows and can be wrong, so check the name on the prompt before you tap Send. Your touch, \
            an incoming offer or leaving Dasher stops an in-flight send at once.
            - Automate dash steps (from 0.6.84) is optional, starts off and asks you to confirm in Settings; until \
            0.6.91 it worked only with Customer delivery messages on, and from 0.6.92 it is its own switch under \
            While dashing, with or without them. From 0.6.87, while it is on, the app sends your default customer \
            messages by itself, without a tap (from 0.6.92 only while its own "Send messages automatically" switch, \
            on unless you turn it off, is on; with it off the steps below run with no message sent), and moves a \
            delivery through Dasher's steps: after you accept, a hello (from 0.6.90 under its own Order \
            acknowledgement switch; from 0.7.26 it greets by first name when the customer's chat shows it, and from \
            0.7.30 read from the chat's own heading; from 0.7.28, only when the pickup screen offers no way into \
            the customer's chat, an automatic message opens Dasher's Current dash screen, reads the name there and \
            opens the chat from that screen's chat button and the one row naming the customer), then Dasher's \
            Directions to the store (from 0.6.91 only after that hello is sent, or after you send or skip its card \
            when it could not be; from 0.7.18, a hello that could not be sent is tried once more, and the \
            directions then open without it); when your phone's precise GPS places you at the store (from 0.6.88: a \
            fix at most 15 seconds old, accurate to 35 metres, within 80 metres of the store, nearly stopped, under \
            about 3 mph, in one spot for 20 seconds, and not while Dasher's own directions still count down 0.15 \
            miles or more), it leaves Dasher's own directions (by their exit control, or Back with Dasher full \
            screen) or brings Dasher back in front of Google Maps or Waze, taps Dasher's Arrived at store (twice at \
            most; from 0.6.88 it first scrolls that control into view if it is below the fold) and leaves any \
            question Dasher then asks to you (from 0.7.63 it closes, by its Got it, a note Dasher lays over the \
            screen after Arrived at store, twice a pickup at most, also after your own tap on Arrived at store, and \
            from 0.7.83, by its OK, the drawer in which Dasher shows your shopping score during a pickup, counted \
            in the same two); if Dasher's pickup screen offers no Arrived at store, the step stops and the \
            directions it left open again, and one more try may follow 90 seconds later (from 0.7.8, up to two \
            more, 20 seconds apart); once Dasher shows you at the store, by its tap or yours, the arrived message, \
            the one message that names the customer; from 0.7.50, on a single order, once you have taken the \
            receipt photo and Dasher then offers Confirm pickup with nothing else asked, a tap on it, once (every \
            pickup step before it stays yours, but for the item check while "Seal bag by social contract", below, \
            is on); from 0.7.56, on any order, also once your own tap has finished Dasher's item check and its list \
            of pickup steps or the order's own screen then offers Confirm pickup, with no tap of yours since, other \
            than those for a receipt photo from 0.7.78 (to 0.7.61 only where it had not offered it before, and with \
            no photo on that list; from 0.7.62 a photo step on it holds the tap back only when no photo was taken \
            there in the last 15 minutes); and from 0.7.51, on a single order, within 15 seconds after that tap, \
            one on the Continue Dasher then shows on the order's screen; after the pickup is confirmed, "On my \
            way", then Directions to the customer. The hello goes only within three minutes of the accept, and "On \
            my way" (from 0.6.97) only within 90 seconds of the pickup while GPS does not place you on the drive. A \
            message goes only into a chat whose own title names the customer, and one it cannot send waits on its \
            card for you. It never acts over Dasher's turn-by-turn directions while you are moving; from 0.7.1, \
            while your phone's GPS shows you parked (under about 2 mph for 4 seconds, 2 from 0.7.8, by a fix at \
            most 10 seconds old) within 75 seconds of the accept or 90 seconds of the pickup, the hello or "On my \
            way" may leave Dasher's directions to send, and then opens them again. From 0.7.1 one arrived message \
            goes per store visit on a single order. From 0.6.96 to 0.7.0 GPS arrival was looser (within 110 metres, \
            accurate to 50, parked 12 then 5 seconds, and from 0.7.8 2 seconds, looked at each time the phone gets \
            a fix), and from 0.6.98 the arrival step also starts when Dasher's own directions say you are arriving \
            within about 260 feet with the phone not moving (from 0.7.8 for 3 seconds). From 0.6.88, while Dasher \
            shows its word "Customer" in place of the name (as it does on the way to the store), or from 0.7.3 \
            shows no customer name at all on the way to the store, the hello goes instead into the chat opened from \
            the delivery screen's own Customer row, only when that chat's title names one person who is not one of \
            the customers of your dash so far, never on a stacked delivery; if that chat's person turns out not to \
            be the customer Dasher names later, no hello goes without a name for the rest of the dash. From 0.7.4, \
            no dash step acts while another of Dasher's own screens is open over the delivery screen; a step still \
            due waits until Dasher's delivery screen is back. From 0.7.5, no dash step starts within 6 seconds \
            (from 0.7.8, 3 seconds; from 0.7.12, 1 second when that tap opened Dasher's directions) of your own tap \
            on Dasher; from 0.7.9 the arrived message goes by itself only within 3 minutes of Dasher showing you at \
            the store, and Dasher's own directions opened after you reached the store (not to a store) count as the \
            pickup, so "On my way" can go while you are still parked there, and (except in 0.7.6) an automatic \
            message is not sent by itself within 2 minutes of your opening a customer's chat yourself: its card \
            shows instead, for you to send or skip (from 0.7.20, not when you left that chat within 8 seconds with \
            nothing tapped in it but the way out). From 0.7.18, when Dasher's delivery screen stands for about 4 \
            seconds with no step under way, no tap of yours and Dasher's directions not yet opened for that part of \
            the delivery, the app opens them, three tries at most, 10 seconds or more apart (from 0.8.1, also when \
            they were open and closed again, such as by a look at Current dash, while a GPS fix at most 15 seconds \
            old shows you driving on at about 13 mph or more and not yet at the store or near the customer: about 4 \
            seconds after your last tap, not again within a minute, three tries at most; from 0.8.14, also once \
            after a pickup, when they were open and closed again while you are still within about 150 metres of the \
            store (100 in 0.8.14): about 6 seconds (20 in 0.8.14) after they closed, with no tap of yours in Dasher \
            since); once its Arrived at store tap is taken and your phone's GPS places you at the store, it counts \
            you as there, and the arrived message may go within 10 minutes while GPS still does (from 0.8.16, while \
            the store's place is not known to the app, Dasher's own page for the order, with its Continue and no \
            Arrived at store or Directions, counts in place of GPS after that tap, for 3 minutes); and it shows a \
            short note when the next step in Dasher is yours. From 0.7.21, the app does not tap Dasher's pickup or \
            drop-off steps (such as Start pickup, a confirmation or a photo), which are yours, other than the \
            Confirm pickup, Continue and item check taps told of here; a message it sends by itself looks for the \
            chat only by Dasher's own chat control, its Current dash screen as told here and the Messages list, not \
            behind other controls; a chat it opened and left unused it leaves again; and Dasher's screen to deliver \
            to the customer, with its Directions, counts as the pickup confirmed. From 0.7.22, Dasher's directions \
            also count as at their end when they say "Arriving at" and "Arriving soon" with no distance, not while \
            the store's known place is over about 150 metres away; and within that distance the arrived message \
            keeps its 10 minutes while you move about. From 0.6.88, on a stacked delivery each pickup is a step of \
            its own (directions to each store, and its arrival; nothing opens for the same store's next order), and \
            the arrived message and "On my way" go by themselves to the customer Dasher's screen names alone at \
            that stop; no hello goes on a stacked delivery, and a card that could not be sent is not shown. From \
            0.7.62, the store-wait update ("Still waiting at" the store, with the minutes waited) also goes by \
            itself, once a customer, while its own Store wait update switch in Message style & stages is on: from 5 \
            minutes after you arrived at the store, only while you are there and before you start the pickup in \
            Dasher, never within 3 minutes of another message, and only from a screen that shows whose order it is. \
            From 0.7.63, the drop-off message (from 0.7.69 a thank-you, "It was a pleasure delivering for you!" or \
            the like, and from 0.7.70 your own signature line under it if you turn that on, off unless you do) also \
            goes by itself, once a customer, while its own Drop-off switch in Message style & stages is on: only \
            after Dasher's last page of that drop-off was read and Dasher then shows its wait for offers or your \
            next stop, within 3 minutes of that, and only into a chat whose title names that customer, opened from \
            Dasher's notification of their last message, from Dasher's list of chats, or by the chat control Dasher \
            shows; from 0.7.76, while Dasher waits for offers, the app gets to that list by tapping Dasher's cog, \
            then the chat button of the Current dash screen it opens and the one row naming that customer, and goes \
            back afterwards. This takes the screen for several seconds between orders; an offer or your touch stops \
            it. If Dasher no longer lets the app reach that chat, the message is not sent and no card shows. The \
            drop-off's own steps stay yours. From 0.7.62, "Seal bag by social contract", its own switch under \
            Automate dash steps, off until you turn it on and confirm, answers Dasher's item check for you: once \
            your own Start pickup tap or photo has brought up Dasher's list of pickup steps, the app taps Verify \
            items, Can't verify items, the reason that says the bag is sealed, and Submit, then Confirm pickup as \
            above, on every order. The app cannot see the bag. It tells DoorDash, in your name, that the bag is \
            sealed whether or not it is; you are responsible for that statement and for checking the order, and a \
            missing or wrong item may be held against you. It chooses no other reason, stops at any page it does \
            not know and at any tap of yours, and leaves an item check you opened yourself to you. From 0.7.45, \
            under its own "Reply to thank-yous" switch (on unless you turn it off), a customer's message that is \
            only a thank-you gets one short fixed reply, such as "You're welcome!", once per customer: by the reply \
            on Dasher's notification where it has one, else in the chat that notification opens, at Dasher's \
            delivery screen or its wait for offers, never over directions; a message with anything else in it is \
            left to you, and the app can still misjudge one. From 0.7.53, with "Holiday wishes" on (on unless you \
            turn it off, in Message style & stages), on a few holidays by your phone's date (New Year's Eve and \
            Day, Easter, July 4, Halloween, Thanksgiving, Christmas Eve and Day) the first message in each \
            customer's chat, or else the reply to a thank-you, adds a short wish such as "Merry Christmas!", once \
            in a chat as far as the app can tell, and a customer's message that is only a holiday wish is answered \
            the same way as a thank-you; not every customer keeps every holiday. From 0.6.88, if the screen goes \
            off or the phone locks during a step, nothing is read or tapped until you unlock it (the app never \
            wakes or unlocks your phone); once it is unlocked and you have not touched it for 2 seconds, with \
            Dasher's delivery screen in front, the step goes on: a message you approved is sent as approved if its \
            stage is still current (within 10 minutes), an automatic step is decided again from what Dasher shows, \
            and directions it was about to open open (within 3 minutes). Directions open as from 0.6.84: if Dasher \
            drops back to the delivery screen, it taps Directions again, three taps at most within 45 seconds, and \
            once they are open it never presses Back, except to leave them at the store as above, or once per \
            customer when your phone's GPS or the directions' own end shows you parked at the customer's, or from \
            0.7.67 within about 45 meters of the address and nearly stopped (from 0.7.64 by the directions' exit \
            control first, and Back only where there is none). Your touch, an incoming offer or another app in \
            front stops a step (from 0.7.32, while the hello after an accept is being sent, for at most 15 seconds, \
            a labeled cover stands over Dasher's Directions button alone: one tap there is held and directions open \
            after the hello, and a second tap skips the hello and opens them); one your touch stopped goes on once \
            you have left the phone alone for a few seconds (from 0.7.20, about 2.5, and up to three times for a \
            message). From 0.8.2, that includes an arrived, store-wait or on-my-way message whose words were \
            already in the message box when you touched the screen: about 2.5 seconds after your last touch, still \
            in that chat, the app checks the chat's title again and taps Send, once, and only if the box holds \
            exactly those words; change them, or leave the chat, and it is not sent this way. From 0.7.20, the \
            arrival step also starts, the phone not moving for 3 seconds, when Dasher's own directions say you have \
            arrived or show no distance over about 260 feet, and the store's address is looked up again while you \
            drive if it was not found. From 0.8.8, so that it works in a drive-through, the arrival step also \
            starts without a stop: within 50 metres of the store by a fix at most 5 seconds old and accurate to 20 \
            metres, for 4 seconds, while you move at no more than about 5 mph, or no more than about 13 mph once \
            Dasher's own directions have closed and it shows Arrived at store. It taps on Dasher's screen and \
            messages customers for you, and it can misread a screen or a GPS fix: a message or an Arrived at store \
            tap you did not want is possible. Turn it off in Settings to send every message yourself. From 0.6.88, \
            while Dasher's own turn-by-turn directions head to a pickup, the floating tab shows that store's name \
            beside it, as Dasher names it.
            - Play the Audio Bible on connect (from 0.7.94) is optional, starts off and asks you to confirm in \
            Settings, under JesusLovesYou.xyz features. While it is on and you connect something to listen on (an \
            aux cord, headphones, Bluetooth or USB audio), the app opens the YouTube app and plays one NKJV Audio \
            Bible playlist from the place you last heard in it, as far as the app could follow it. It leaves a call \
            or other audio alone, and waits up to 10 minutes for an offer, a dash step or the lock screen. Over \
            Dasher or a map it goes back to that app once YouTube plays; for those seconds YouTube covers it. \
            YouTube is not part of {app}, and its own terms, advertisements and data use apply.
            - Time-aware scoring (from 0.6.46) is optional and starts off, in How offers are judged. It compares \
            the value of retained standalone offers near the current local time with offers overall, using your \
            current minimums for every comparison. It can raise or lower a standalone score by at most 25%, and \
            therefore change which offers are declined in either Strict or Area mode, with or without Autopilot. It \
            uses up to the last 200 retained offers from the last 28 days, including declined offers, with more \
            weight on recent days; add-ons, paused observations, skipped stores, apparent misreads and unread \
            scores are excluded. It needs at least 30 eligible offers overall and 12 within 90 minutes of the local \
            time across at least three dates. Until then it uses the normal score. Estimates use medians and are \
            pulled toward no adjustment when evidence is sparse. Updates apply only between offers at the existing \
            safe point. Your minimums are unchanged; the existing hard maximum stops, unknown-fact review, strict \
            add-on checks and separate strict automatic-acceptance checks remain. Offer details show the applied \
            factor, sample counts and score before adjustment. Turning the switch off restores scoring without this \
            adjustment. Local history is evidence of past offers, not a forecast or promise about earnings.
            - It reads the Dasher app's screen and notifications on your phone, through Android's accessibility \
            service and notification access, which you turn on yourself. From 0.6.57 it reads each offer even with \
            no rule set (tapping nothing), so that an offer you accept can set your minimums: until 0.6.68 only \
            while acceptance learning was on (with it off and no rule set, it read nothing of Dasher's screen); \
            from 0.6.68 learning is always on. While auto-decline is paused (from 0.6.35), it still reads each \
            offer on Dasher's screen and shows its score and what auto-decline would do, and taps nothing; offers \
            read while paused do not count for Autopilot, but from 0.6.59 an offer you accept yourself while paused \
            sets your minimums as when auto-decline is on. Turning {app} off in Android's Accessibility settings \
            stops all reading of Dasher's screen.
            - It compares each offer with your active minimums: pay per stop, pay per mile and pay per hour of \
            Dasher's time estimate, plus an optional maximum number of stops. Pay per stop (from 0.6.12, when it \
            replaced the minimum pay, keeping its number) is asked for each stop Dasher shows, the pickup included \
            (from 0.6.14): twice for a single order, which Dasher counts as two stops, three times for three stops, \
            four times for four, so $5 a stop asks $10 of a single order and $15 of three stops. When 0.6.14 began \
            counting the pickup, your number was not changed, so a single order asks twice what it did under 0.6.12 \
            and 0.6.13. When an offer's stops are not read, it stays for review unless its pay misses even one \
            stop's worth or another minimum. Area mode is the default (from 0.6.27, and set once then for earlier \
            installs, whose Strict could not be told from the earlier default): stronger pay or rates can \
            compensate for weaker ones in the combined score. Strict mode checks every active minimum; choose it in \
            How offers are judged, the word in the radar's middle on the homepage. Maximum stops remains a hard \
            limit, missing required facts stay for review, and add-ons remain strict. An offer permitted by the \
            filter is not an accepted delivery. When an offer fails the chosen rules, the app can tap Decline and \
            Dasher's confirmation for you. Settings' Auto-decline slider (from 0.7.25; from 0.6.35 a switch for 10 \
            seconds) sets how long an offer shown on Dasher's screen while Dasher is in front has shown before it \
            is declined, from 0 (at once, unless you change it) to 10 seconds, or Off, which pauses auto-decline: \
            with 1 second or more, it is declined only once it has shown that long, or at once when its countdown \
            has 3 seconds or less left; your touch on the screen or a tap on Dasher in that time leaves it to you. \
            Offers it handles while you are in another app, from Dasher's notification or with Peek, are still \
            declined at once. From 0.6.18 it confirms only a decline question worded as Dasher's usual one ("Are \
            you sure you want to decline this offer?"), seen in the developer's own reports; any other question, or \
            one saying declines are limited or that another decline would end your dash, is left to you and \
            auto-decline pauses until you resume it. An offer already left to you stays yours if you change your \
            rules while it shows; the new rules judge the next offer. Autopilot is on by default (from 0.6.2, and \
            turned on once then for earlier installs), with pay first as its goal (from 0.6.18, when it replaced \
            the suggested acceptance-rate goal of 70%: once, a 70% goal moved to pay first, since it could not be \
            told from the suggested one, and a 50% goal stayed) until you choose a goal that protects your \
            acceptance rate (Reach Platinum, 70% or 50%); you can turn it off from its chip on the homepage. From \
            0.6.62 (the one-minimums model) Autopilot applies one bar, between 10% and 100% on the scale scores use \
            (your minimums, or from 0.6.68 your best accept, below), using your recent offers, how often they come \
            and the acceptance rate Dasher shows: with pay first it stays at 100% unless fewer than one in five of \
            your last 100 offers would pass, and with an acceptance-rate goal it is the highest bar, at most 100%, \
            at which enough of them would pass for the goal. From 0.6.64 it is also never above the bar your own \
            accepts set (see Acceptance learning). It never asks more than your minimums, and it never changes \
            them. An offer's score is its pay as a share of what your minimums ask of it (from 0.6.64; in 0.6.62 \
            and 0.6.63, of your minimums at the bar). From 0.6.68, 100% is your best accept: the highest such share \
            of an offer you accepted yourself among the offers the app keeps, held to at most 100% of your \
            minimums. Every score is then that share as a percent of your best accept's, so the best offer you \
            accepted scores 100%, and the bar is a percent on the same scale; with no accepted offer to go by, 100% \
            is your minimums themselves. Your best accept is worked out again from your history whenever it or your \
            minimums change, and Clear history removes it. Because it follows your minimums, raising one minimum \
            also lowers your best accept's share of them, so it changes how pay per stop, per mile and per hour are \
            weighed more than how much an offer must pay overall. An offer passes at the bar or above, and an offer \
            below 100% that passes a lowered bar says so; it is left to you unless you turned on auto-accept. The \
            chart scores every offer on that scale against your current minimums and draws the bar as a line, so a \
            tree above it would pass now, with a line where your minimums themselves stand (above 100% while your \
            best accept scores under them). From 0.6.29 to 0.6.61 Autopilot also kept separate working minimums set \
            by your accepts and held its bar, between 10% and 150%, at an accepted offer's score or just above an \
            offer you declined, for the next 24 offers; 0.6.62 removes those working minimums and holds, and an \
            offer you accept yourself now sets your minimums instead (see Acceptance learning). From 0.5.1 to \
            0.6.20 Autopilot also raised saved minimums, at most 10% at a time, with Let my minimums grow to turn \
            that off; that growth and its switch were removed in 0.6.21. A growth made before 0.6.21 keeps its note \
            on the homepage, with Undo, until you tap it or your minimums change another way. Auto-accept starts \
            off. If you separately enable it in Settings, it can tap Accept on any complete standalone offer the \
            filter passes, by the same rule, score and bar that judge every offer, committing you to that delivery \
            (from 0.6.68). So when Autopilot lowers its bar for an acceptance-rate goal, it can accept offers well \
            below your best accept. Before 0.6.68 it asked every active minimum strictly at 100% or more, even in \
            area mode, and never took an offer that passed only a lowered bar. Automatic acceptance leaves add-ons \
            and unclear offers to you. Add-ons are judged strictly at the current bar by the miles and minutes each \
            one adds: its added pay must meet your pay per mile and pay per hour for them. From 0.8.3, pay per stop \
            is not asked of an add-on, unless it is the only one of the three you set. For example, +$4 for +1 mile \
            and +2 minutes earns $4 per mile and $120 per hour.
            - It also declines a standalone offer from a store you put on your skip list (from an offer's details; \
            Settings → Skipped stores removes one), whatever it pays, when it reads that store's name on Dasher's \
            screen. An offer from two stores is declined when either is on the list; an offer whose store it cannot \
            read is judged by your rules as usual. Store names can be misread.
            - Acceptance learning is always on (from 0.6.68; before, on by default, with a Learn button on the \
            homepage that turned it off and on, now gone). Each positively confirmed manual standalone acceptance \
            (an offer you accepted yourself, including one you took back from the app's decline before it tapped \
            Dasher's confirmation) changes your minimums or the bar. From 0.6.68, each active minimum it beat (pay \
            per stop, the pickup included, pay per mile or pay per hour) rises to that offer's own rate, rounded \
            down to the cent, whatever it scores, so your minimums are the highest each measure has been on an \
            offer you accepted; the others stay, and it never lowers one. (From 0.6.64 until 0.6.68, only an accept \
            scoring 100% or more of your minimums raised them; in 0.6.62 an accept set each minimum to its own \
            rate, up or down, and in 0.6.63 it moved all of them together by its score.) Then the bar your accepts \
            set follows its score with those minimums: if it scores 100% or more (it is your best accept), that bar \
            goes back to 100%, unless you are below your acceptance-rate goal; if it scores under 100%, that bar \
            becomes its score, so offers like it pass; after an earlier accept that scored less, that raises it, \
            though Autopilot's bar still goes no higher than your goal allows. With no minimum set, an acceptance \
            sets each to what that offer paid on it. A measure you turned off stays off. A note on the homepage \
            says what changed, with Undo, which puts back your minimums from before that acceptance; Undo last \
            change in How offers are judged does the same (from 0.6.68; before, in Learned minimums). Undo is \
            conditional and cannot overwrite a later change of yours, Clear history or another acceptance. Merely \
            passing, timing out or disappearing is not an acceptance. Automatic accepts, declines, add-ons, \
            ambiguous outcomes and offers whose pay was not read do not change them; a paused auto-decline does not \
            stop it (from 0.6.59). Before 0.6.62, learning kept separate best-ever learned minimums that only rose \
            and applied alongside your saved minimums (from 0.6.61 a raise became your saved minimum at once; \
            before, a note offered Adopt); 0.6.62 makes any learned minimum still asking more than a saved one your \
            saved minimum, once, and then removes the learned bests. From 0.6.54 Clear history sets your minimums \
            back to the typical ones ($2.00 a stop, $1.00 a mile and $15 an hour); your other rules stay. Learning \
            is local and makes no promise about earnings or future offers.
            - If Dasher reports an error after that first Decline and leaves a recognized empty or map-only screen, \
            it can press Back and retry the same offer, at most twice within the original attempt's time limit. It \
            checks the offer again before retrying. Your touch, a new offer, locking the phone or leaving Dasher \
            stops this recovery; an unknown loading screen alone never permits it.
            - Peek is on by default after you accept the current notice. On an unlocked, quiet phone it can briefly \
            open Dasher for a fresh background offer and apply your normal rules. It can return to the app you were \
            using after completion evidence; while navigation is detected, it also returns for passing or unclear \
            offers and leaves a card. Otherwise those offers stay in Dasher. If Dasher opens without showing the \
            offer's details, Peek may tap Dasher's ⚙ button once when Dasher shows Finding offers, else Dasher's \
            own offer notification once; if they still don't show, it leaves a card saying so and, while you \
            navigate, returns to your map first. When Dasher is already on screen (in front or beside the app) \
            still showing its wait for offers 5 seconds after an offer's notification, with none of that offer \
            drawn, Peek may tap Dasher's ⚙ once the same way (on Finding offers, after 2 seconds without your \
            touch), else that notification once; never over another of Dasher's screens or after you touch Dasher. \
            Your touch on Dasher or an app switch ends that automatic return (a touch made before Dasher appeared, \
            meant for the app you were in, still lets a completed automatic decline take you back). If the phone \
            locks during Peek, Peek waits up to 60 seconds for you to unlock it; an offer that arrives while the \
            phone is locked can be opened when you unlock within 40 seconds of it, unless you open Dasher yourself \
            first. Within a minute of an offer's first notification, a re-post of it does not open Dasher again \
            when you already had that offer in Dasher or may have accepted it. After repeated withdrawn offers or \
            failed launches, Peek pauses itself until your next dash or for 15 minutes; after an error, until your \
            next dash or until you tap Resume on the homepage. Peek never turns off its Settings switch. You can \
            turn Peek off in Settings.
            - When you tap one of its offer cards, it opens Dasher; if Dasher comes up without the offer, it may \
            tap Dasher's ⚙ button once on its Finding offers screen (after 2 seconds without your touch), else \
            Dasher's own offer notification once. After an offer that left you in Dasher from a navigation app ends \
            without being accepted, a Back to map button can take you back; it opens your map only when you tap it.
            - During an active dash with auto-decline on and a rule set, it keeps your unlocked screen from timing \
            out, whatever app is in front, while it has seen something of the dash in the last 15 minutes or Dasher \
            shows it, unless the dash is paused in Dasher, a call is under way, battery saver is on, or the battery \
            is at 20% or less and not charging. It never wakes or unlocks the phone; the power button still turns \
            the screen off. This uses more battery.
            - While it declines an offer on screen, it can turn media and alarm sound down for a moment and then \
            put them back. During Peek, a delivery or turn-by-turn navigation it touches only the alarm stream, \
            leaving media and navigation audio alone. You can turn this off in Settings.
            - A tap is a request to the Dasher app, not a confirmation from DoorDash. Hiding a notification does \
            not decline an order.
            - It updates itself from its public signed update feed without requiring an account. An update it finds \
            by itself during a dash waits until the dash ends or, from 0.7.53, until Dasher shows its wait for \
            offers with no offer or order under way, unless the update asks you to accept its notice again; the app \
            closes for some seconds as it installs, and an offer that comes just then may not be read, filtered or \
            declined; it also installs, after checking the update again, once Dasher shows its home screen from \
            before a dash, or once nothing of a dash is seen for 30 minutes while Dasher is not in front (before \
            0.7.95, and still for an update that asks you to accept its notice again, 8 hours with the screen off). \
            From 0.7.95 an update that does not install by itself shows one notification, and your tap on it, on \
            Install now or on Updates installs the update; Android may still ask you to confirm.
            - Use Feedback & help in Settings to send general feedback or choose a recent offer; Send feedback on \
            an offer's ticket opens the same screen with that offer selected. Feedback and offer reports are \
            accountless and are sent only when you tap Send. Masked diagnostics go only with Share anonymous \
            diagnostics (off by default) turned on: after each dash and with the feedback you send. From 0.6.34 \
            that one switch covers every diagnostic, the offer timing study included, and the update turns it off \
            for everyone until they turn it on. A report the app offers after a stop sends them once, when you tap \
            Send. The privacy text says what each sends, where it goes and how long it is kept: unsent submissions \
            wait on the phone for at most 7 days, and the feedback service keeps them for 90 days. From 0.8.5 you \
            can add your email to feedback if you want a reply; it is optional. Sending feedback does not guarantee \
            a reply, review or fix.
            - Once a day it sends the feedback service one anonymous count, so the developer can see how many \
            people use the app: its version, whether this install was counted before and a random code made new \
            each day. It is on by default; turn it off with Send an anonymous daily count in Settings. The privacy \
            text says what it sends and how the service keeps it (as daily totals for 400 days, and briefly what \
            lets each count once).

            ## Your responsibilities

            - Your Dasher account and your agreements with DoorDash are yours. DoorDash's terms ban automated tools \
            that read or collect data from its apps, and {app} is one, so DoorDash could limit or deactivate your \
            account. You decide whether to use {app}, and you accept that risk.
            - Obey traffic laws. Do not handle your phone while driving; set your rules before you drive and pull \
            over to look at offers. {app} is not a safety device.
            - Check your Dasher history. {app} can misread an offer, decline an offer you wanted, accept an offer \
            you did not want, or fail to act. An automatic Accept request does not prove DoorDash accepted it; \
            check the actual delivery state.
            - You must be 18 or older to use {app}.

            ## No warranty

            {app} is provided "as is" and "as available", without warranties of any kind, express or implied, \
            including warranties of merchantability, fitness for a particular purpose, accuracy and \
            non-infringement, to the extent the law allows.

            ## Limitation of liability

            To the extent the law allows, the author of {app} is not liable for any loss or damage arising from \
            your use of it or your inability to use it, including lost earnings, missed, accepted or declined \
            offers, limits on or deactivation of your Dasher account, fines, or lost data.

            ## Licence

            {app} is free and open-source software under the MIT License in LICENSE. That license grants the rights \
            to use, copy, modify and distribute the software, subject to its copyright and permission notice. These \
            terms do not limit the rights granted by the MIT License. Its source code is public, in the project's \
            GitHub repository: <https://github.com/Dillxn/dasher-offer-filter>. Tips are optional gifts to the \
            author and buy nothing.

            ## Governing law

            These terms are governed by the laws of the State of Ohio, United States. Where the law of the place \
            you live gives you rights that an agreement cannot take away, these terms do not take them away.

            ## Changes

            These terms may change. When they change in substance, the app shows its notice again before it reads \
            or acts on anything more. From 0.7.94, a new optional feature that starts off is instead explained in \
            its own confirmation, and does nothing until you turn it on there.

            ## Contact

            For privacy, data-deletion and security requests only, email privacy@offerfilter.org. Send everything \
            else through Feedback & help in the app's Settings.

            ## Stopping

            You can stop at any time: pause the filter, disable auto-accept or Automate dash steps, turn off the \
            app's screen reading and notification access in Android's settings, or uninstall it.
            """;

    private static final String PRIVACY_TEXT_1 = """
            # {app} privacy

            Beta privacy policy, effective 31 December 2026 · for {app} 0.8.5

            {app} does not require an {app} account and has no ads or mandatory analytics. It does not sell or rent \
            your data. Offer reading and decisions happen on your phone. Update requests, feedback you send, the \
            optional anonymous diagnostics, the anonymous daily count (on unless you turn it off), place-name \
            lookups, optional delivery-address lookups and links you choose to open can send information to the \
            services described under What leaves the phone. The developer's public project identity is Dillxn. \
            {app} is beta software, and this text changes with it (see Changes).

            ## What it reads on the phone

            - Customer delivery messages (from 0.6.71; off by default in Settings): while turned on during an \
            active delivery (from 0.6.92 also while Automate dash steps is on, which no longer needs Customer \
            delivery messages on), the app reads the customer's first name, store name, food items, drop-off style, \
            delivery cues and (from 0.6.81) pickup/delivery street addresses from Dasher's screen, together with \
            your phone's existing GPS fix if location is allowed, strictly in memory on this phone to suggest \
            fixed-template messages (no AI or language model), show your GPS status relative to the store and \
            destination, and avoid premature drop-off prompts before you leave the store or reach the customer. \
            Nothing is sent unless you tap Send on the prompt, or (from 0.6.87) Automate dash steps is on, which \
            sends the default hello, arrived, on-my-way and (from 0.7.62) store-wait messages and (from 0.7.63) the \
            message after a finished drop-off by itself to the customer the delivery screen names, or named until \
            the drop-off was over, checked against the chat's own title as when you tap Send. From 0.6.87, with \
            Automate dash steps on, the app also looks at your phone's latest GPS fix every few seconds on the way \
            to the store (its position, accuracy, age and speed, in memory only) to tell when you have arrived, and \
            from 0.7.8 also each time the phone gets a fix during a delivery, through Android's passive location \
            provider, which tells of fixes other apps (such as Dasher's directions) already asked for and asks \
            nothing of the GPS itself; the log notes that arrival with its distance from the store in metres and \
            the fix's accuracy (from 0.6.88 also how long you stood still there and your speed), never coordinates \
            or an address. From 0.6.88, for a hello sent while Dasher shows "Customer" in place of the name, the \
            app keeps the first names of your dash's customers in memory for up to 8 hours, never written, so that \
            hello never goes into a chat naming one of them, and the one name that hello's chat showed until Dasher \
            names the customer. To enter the message you approved, the app puts that exact text on Android's \
            clipboard for a moment and pastes it into Dasher's chat (from 0.6.82), clearing the clipboard right \
            after the send or when it stops. From 0.6.84, while sending, it also reads the names Dasher shows on \
            its chat and Messages screens, in memory only, to check that the message goes to the customer it was \
            written for. Customer names, items, addresses, coordinates and message text are cleared when the \
            delivery ends, the customer switches (from 0.6.88, on a stacked delivery each customer's are kept, in \
            memory, until the delivery ends, so no message goes to them twice), you turn the switch off, you clear \
            history or screen reading stops (from 0.6.88, a message you approved that the screen going off stopped \
            is kept in memory for at most 10 minutes, to send once the phone is unlocked), and are never written to \
            storage, logs, history or reports; from 0.7.31 the app does save on the phone, so that a restart or an \
            update sends no message twice, which kinds of message (such as hello or arrived) were sent, skipped or \
            started on the delivery under way and whether one named the store, with each customer as a two-byte \
            code made from their first name and a random number new for each delivery, which many names share (no \
            name, store, address or message text; never sent anywhere; deleted when Dasher shows the delivery is \
            over, when you forget the route, clear history or turn the messages off, and never used more than three \
            hours after it was written); besides that, only your own preferences (on/off, tone, enabled stages, \
            emoji toggle, holiday wishes toggle, optional sign-off first name and, from 0.7.70, the drop-off \
            message's signature line and its switch, from 0.6.84 the Automate dash steps switch, and from 0.7.62 \
            its Seal bag by social contract switch) are saved on the phone, and logs note only fixed-word stage and \
            step events, never a name. From 0.6.89, when you tap a control in Dasher during a delivery and Dasher's \
            chat opens right after, the app saves that control's view id on the phone (Dasher's own code name for \
            the button, such as "chat_button"; never a label, a name or anything of the customer's) so its sends \
            open the chat the way you did; Clear history removes it, and when no chat is found the log lists the \
            view ids of the controls Dasher's screen offered.
            - When you enable Time-aware scoring (off by default, from 0.6.46), existing retained offer timestamps \
            and numeric facts are compared on this phone by local time of day. Only eligible offers from the last \
            28 days of the existing last-200 history are used; this does not lengthen retention or create a second \
            offer history. The device's current time zone interprets those timestamps, including older ones; the \
            app does not recover an earlier time zone or infer a market from location. The switch is saved, and a \
            decision's numeric scoring snapshot records its multiplier, nearby and overall sample counts, number of \
            nearby dates, and local reference minute. Working estimates live in memory and are recomputed after \
            restart. Clear history removes their evidence and the snapshots. No new screen content, location fix, \
            identity or network request is collected for this feature. Existing optional diagnostic reports can \
            include the decision's score and whether time-aware scoring is on, under the same reporting choices \
            described below.
            - From 0.6.68, the offers you accepted yourself in the existing last-200 history are scored again on \
            this phone against your current minimums to find your best accept, which sets what 100% means for every \
            score. Nothing new is kept: it is worked out from that history whenever it or your minimums change, and \
            Clear history removes it with the history. A decision's numeric scoring snapshot records the best score \
            it was judged against; Feedback about a selected offer includes it with your current rules, and the \
            summary after each dash (with Share anonymous diagnostics on) says it as a percent.
            - Dasher's screen, through Android's accessibility service, while Dasher is on screen or in its half of \
            a split screen: each offer's pay, miles, time, stops and displayed total item count, and the other text \
            Dasher shows, which can include store names, customer names and addresses. From 0.6.57 it reads \
            Dasher's screen even with no rule set, as while paused, so an offer you accept can set your minimums: \
            until 0.6.68 only while acceptance learning was on (with it off and no rule set, it read nothing of \
            Dasher's screen, and Android's list of windows alone placed its tab); from 0.6.68 learning is always \
            on, so this is always so. While auto-decline is paused (from 0.6.35; before, it read nothing then \
            either), it reads Dasher's screen as it does when on, to show each offer's score and what auto-decline \
            would do, and taps nothing; turning {app} off in Android's Accessibility settings stops all reading of \
            Dasher's screen. Map views it recognizes inside Dasher's screens are skipped, not read, except while it \
            checks a failed decline or an automatic Accept, or when a map's own label shows a sign of an offer; \
            whether Dasher's maps are recognized depends on how Dasher draws them. From 0.6.88, while Dasher's own \
            directions head to a pickup, the store's name as Dasher shows it there is drawn beside the filter tab \
            over Dasher; it is not kept.
            - On Dasher's decline question ("Are you sure you want to decline this offer?"), whether the decline is \
            the app's or yours and whether Autopilot is on or off: the acceptance-rate percentage Dasher shows, and \
            whether Dasher says declining that offer does not lower your acceptance rate. See Autopilot and your \
            acceptance rate below.
            - On Dasher's Ratings page (from 0.6.60), whenever you open it with a rule set or learning on: your \
            overall rating, the marks on its rating bar, and your acceptance rate with its points; on its \
            acceptance-rate page, the acceptance-rate bands and their points. Only these numbers are kept, for \
            Autopilot's Reach Platinum goal; your other rating factors (completion, on-time, quality, customer \
            rating and orders) are read on the screen like any other text but not kept. See Autopilot and your \
            acceptance rate below.
            - A customer's message, when Dasher's own notification shows it (from 0.7.45): only while Automate dash \
            steps sends messages by itself and "Reply to thank-yous" is on (on unless you turn it off, in Message \
            style & stages), and only during a delivery or up to 8 hours after one of the dash. Fixed word lists on \
            this phone (no AI or language model) check whether the message is only a thank-you or, from 0.7.53 with \
            "Holiday wishes" on, only a holiday wish; if it is, one fixed reply goes to that customer, by the \
            notification's own Reply or by opening the chat it leads to and checking its title. The message's words \
            stay in memory for that check and are never saved, logged or sent. Diagnostics may say that such a \
            notification came, its title in fixed words with names masked, and whether it was a thank-you or a \
            holiday wish.
            - Dasher's notifications, through Android's notification access. Android shows the app every \
            notification; it ignores every app but Dasher. To decide whether a card of its own is needed, it also \
            checks how Android ranks Dasher's offer notification: whether it can pop up or sound, whether it \
            sounded, and whether Do Not Disturb lets it through. It remembers which of Dasher's notification \
            channels its offers came on and whether that channel alerts by itself. Its logs note that channel's \
            sound, vibration and importance settings, whether the notification asks to fill the screen, and the \
            names (never the values) of the notification's fields.
            - Dasher's short error messages (toasts), through accessibility, only to recognize a failed decline. \
            Their wording is not stored or sent; recovery logs keep a fixed error category and attempt counts.
            - Peek, on by default after the current notice is accepted, can briefly bring Dasher forward to read a \
            fresh background offer, or one that arrived while the phone was locked, right after you unlock it \
            (within 40 seconds of its notification, while that notification is still up). To return you afterward, \
            it checks Android's window information and the app identifier of the app previously in front. It does \
            not read that app's text. To tell which app a window belongs to, it asks Android once for that window's \
            top element and uses only its app identifier. It also checks screen lock, keyboard and window state, \
            call/audio mode, and Android's available microphone/camera-in-use indicators; it does not record audio \
            or images. If Dasher opens without showing the offer's details, or is already on screen still showing \
            its wait for offers 5 seconds after an offer's notification, Peek (or, after you tap one of the app's \
            offer cards, the screen reader) may send Dasher's own offer-notification tap once for that offer, an \
            intent Dasher itself made, or, when Dasher shows its Finding offers screen, tap Dasher's ⚙ button once \
            instead (after a fresh read, never within 2 seconds of your touch); when you tap a card saying Dasher \
            didn't show the offer, it opens Dasher's own offer screen first, and Dasher's launcher if nothing of \
            Dasher's comes up.
            - When you tap one of the app's offer cards, it checks Android's window information and the identifier \
            of the app you tapped it from, only to offer a Back to map button when that app is a navigation app \
            (Google Maps, Google Maps Go or Waze). After an update installed while {app}'s screen was open, it \
            checks which app is in front the same way (window information and that app's identifier, never its \
            text), to reopen {app} only over its own screen or the home screen.
            - What YouTube plays (from 0.7.94), only while **Play the Audio Bible on connect** is on (off by \
            default, with its own confirmation in Settings): through Android's media sessions, which notification \
            access allows, the title, channel, length, position and play or pause state YouTube gives for what it \
            is playing, to recognize the videos of one NKJV Audio Bible playlist by a list inside the app. Anything \
            else YouTube plays is compared with that list in memory and not kept. When a listening device connects, \
            it also checks whether any other app is playing, never what. Android tells it which audio devices are \
            connected: their kind and name are used in memory only, to tell a new connection from a dropped one.
            - When a finger lands on the screen, as a time only. While it declines an offer (and for a few seconds \
            after), while it checks an offer before an automatic Accept, while it waits the seconds you set on the \
            Auto-decline slider before declining an offer (from 0.7.25; from 0.6.35, 10 seconds with a switch), and \
            before and during a peek, an invisible one-pixel watch notes when a finger lands, so your touch hands \
            the offer back, keeps a waiting offer yours or keeps Peek from opening Dasher; the touch still goes \
            where you touched. It never learns a touch's position or what was touched; {app}'s own screens, and \
            from 0.7.32 its cover over Dasher's Directions button while the hello after an accept is being sent, \
            note when they are touched, so in split screen a touch on {app}'s half is not taken for one on \
            Dasher's. Touch times stay in memory; the logs say only that a touch came, how soon after the app's own \
            tap, and whether it was on {app}'s half.
            - For the screen hold during a dash (see Your choices): whether the phone is on and unlocked, whether a \
            call is under way, the battery level, whether it is charging and whether battery saver is on. It looks \
            at no other app's windows or words for it.
            - Approximate location, only if you allow it, for the offer map. Auto theme can use the same existing, \
            fresh approximate location while the offer map is enabled, to calculate sunrise and sunset on the \
            phone. Theme selection never requests a new location fix or precise location. If you separately turn on \
            Customer delivery messages and allow precise location (from 0.6.81), it also reads the phone's existing \
            precise GPS fix strictly in memory during an active delivery to compare your position against the \
            pickup store and drop-off destination; offer areas, place-name caching and theme selection still use \
            approximate location only.
            - Android's own record of how the app last stopped (Android 11 and later), to notice a crash or a stop \
            for not responding.
            - Android's own settings for {app} itself, to show setup's page, the homepage's update line and \
            Settings' rows: how {app} was installed (Android 13 and later: from a downloaded or local file or an \
            app store, and the name of the installing app); Android's restricted-settings record for {app}, where \
            Android lets the app read it; whether Accessibility and notification access are on for {app} and \
            connected; whether its notifications are allowed; whether it may install its own updates; and whether \
            Android limits its background battery use (the Restricted battery setting, or the restricted standby \
            bucket on Android 11 and later). Apart from how Android ranks and sets up Dasher's offer notifications \
            (above) and, for reports, Dasher's version and how its launcher screen starts, it reads no other app's \
            settings.

            Before you accept the current first-run notice, it reads none of this and sends no feedback, \
            diagnostics or daily count, with three exceptions that read no words: the channel a new notification of \
            Dasher's came on, to post one reminder that the app is paused; after an update, which app is in front, \
            to reopen {app} only over its own screen or the home screen; and whether Android lets it install its \
            own updates. It checks for updates only once you accept the current notice (from 0.6.18), and accepting \
            it runs the first check.

            ## Optional offer timing study

            The offer timing study is part of **Share anonymous diagnostics** (from 0.6.34; before, Settings \
            offered it as a separate choice, “Include future offer timing study in diagnostics I choose to share”). \
            It records nothing while that switch is off. Turning the switch on starts a fresh study; turning it \
            off, or Clear history, ends it and removes its data from this phone and from unsent reports. The update \
            to 0.6.34 forgets the separate choice and removes what it kept. Accepting the notice never turns the \
            switch on.

            While it is on, new observations are processed locally to compare an estimate frozen before an outcome \
            with subsequently observed waiting and numeric offer quality. This study uses a separate instance of \
            the existing historical-mean estimator, trained only on observations made since the switch was turned \
            on (and reset after a process, session or policy change); it is not a claim to capture DoorDash's \
            algorithm or every homepage estimate. It stores no old waiting-history export. Records contain \
            method/schema versions, the estimate or an unavailable marker, actual evidence counts and exposure, a \
            last-complete-wait baseline when available, normalized filter score/bar, a local sequential policy \
            epoch, UTC hour without date, numeric pay/miles/minutes/stops/items, fixed requested-action and \
            observed-outcome categories, touch-takeover evidence and explicit unknown/censor reasons. It does not \
            compute or invent prediction confidence. Hidden, locked, paused, disconnected and missing time is not \
            counted as observed waiting; unfinished waits remain censored. Requested taps are not proof of \
            acceptance or decline. Time, location, demand and unseen offers confound this observational comparison.

            The study retains at most 32 result rows and up to 200 new numeric training samples, for at most 24 \
            hours during use; training and live timers are not restored after restart. Its report section is at \
            most 10,000 characters and ten recent rows, with omission counts, inside existing report limits. No \
            customer/merchant text, address, coordinates, raw nodes/screenshots, account/device identifier, \
            acceptance rate, Autopilot goal/plan, configured minimum amounts or free text is included. The feedback \
            dialog's Preview shows the study section with the rest of what goes. Study data goes only with the \
            diagnostics the switch sends: with feedback you send and in the capped summaries after each dash. It \
            uses the same feedback recipient, queue limits and stated 90-day server retention below; this candidate \
            does not establish that server retention has been verified. Existing automatic-summary exclusions \
            remain unchanged.

            Uncheck and save to stop new study collection/sharing and discard local study data and study sections \
            in unsent reports. Other feedback and the automatic-report choice remain unchanged. An emptied \
            study-only report part carries a fixed omission notice so the ordinary report can finish under its \
            original submission token and part count. Clear history also removes study data and invalidates \
            prepared study sections. A report already sent or a request already in flight cannot be recalled by \
            these controls. No driving/filter/acceptance behavior changes. Review before sharing; numeric \
            combinations can still be identifying in context.

            """;

    private static final String PRIVACY_TEXT_2 = """
            ## What it keeps on the phone

            - Your rules (pay per stop, per mile, per hour and max stops) and when your current minimums took \
            effect, your separate auto-accept choice (off by default), and Autopilot's settings: whether it is on, \
            your goal (pay first, the default from 0.6.18, or an acceptance rate of 70% or 50%) and whether you \
            picked it yourself in its goal question, its current bar and whether you have answered that question \
            (until 0.6.21, also whether Let my minimums grow was on; that choice is removed from the phone with the \
            growth it switched). What else Autopilot keeps is under Autopilot and your acceptance rate below.
            - Your scoring-mode choice, and whether you picked it yourself: area mode is on by default (from \
            0.6.27, and set once then for earlier installs). Acceptance learning is always on (from 0.6.68, when \
            its Learn button was removed and learning turned on once for everyone; before, on by default from \
            0.6.1, with a switch). From 0.6.62, a positively confirmed manual standalone acceptance changes your \
            saved minimums or the bar your accepts set: from 0.6.68 it raises each minimum it beat to that offer's \
            rate, whatever it scores (from 0.6.64, only one scoring 100% or more did), and then, by its score with \
            those minimums, puts that bar back at 100% (unless you are below your acceptance-rate goal) or sets it, \
            a whole percent, to its score (with none set, each minimum is set to what it paid on that measure); \
            nothing else is kept of it here. From 0.6.63 each accepted offer's line in the decision history also \
            says whether it set your minimums or the bar and, if not, why, in fixed words. The Undo record keeps \
            that bar before and after too, and Clear history resets it to 100%. Automatic accepts, declines, \
            add-ons and ambiguous outcomes do not change them; unknown facts leave their measure alone. The app \
            also keeps a bounded local identity record to prevent the same acceptance counting twice and a \
            generation marker to reject stale observations. Each change keeps your minimums before and after it, \
            its identity and time, for a conditional Undo (on the homepage's note until you close it, and in \
            Learned minimums) until a later change, another acceptance or Clear history invalidates it. Before \
            0.6.62 learning kept separate best-ever learned bests (pay and its stops, and exact pay-per-mile and \
            pay-per-minute pairs) beside your saved minimums; 0.6.62 makes any that still asked more your saved \
            minimums, once, and deletes them, with Autopilot's working minimums, any pending update, the learned \
            raise's note and the adoption record. Earlier decision snapshots keep their original numeric \
            requirements and model for provenance until Clear history, eviction by newer decisions or uninstall. \
            Clear history and uninstall remove the decision history and the Undo.
            - The latest 200 decisions: when, the pay, miles, minutes, stops and total items read, a numeric local \
            snapshot of the requirements used (before 0.6.62 also learned and independent Autopilot ones), whether \
            the offer declared items or shopping, the result, what the app did, the recorded scoring model and \
            score (strict pay fitness or area fitness; from 0.6.52 an add-on's line also keeps the pay, miles, \
            minutes, stops and items of your route before it and of the whole route after accepting it, and its \
            score is calculated from the added work for new decisions and under the original rules for earlier \
            decisions), the bar it was judged at and whether Autopilot set that bar, whether Dasher said declining \
            it does not lower your acceptance rate, what was seen of it afterward (accepted, declined by hand, or \
            not counted and why), and a few masked lines read from the offer. From 0.6.58 each line also keeps the \
            masked text read of the offer (Dasher's screen down to the offer's Accept, never a payment, account or \
            earnings screen, or Dasher's notification), at most 40 labels and 1,500 characters, and the line's \
            figures are worked out from that text again each time the history is read. This history has no \
            age-based expiry: entries remain until newer decisions replace them or you clear history or uninstall. \
            From 0.6.48, when it is full, the oldest offer whose pay was never read and that decided nothing (not \
            accepted, not declined by the app or by you, with no acceptance-rate outcome), at least 30 minutes \
            older than the newest, is replaced first, so offers the app could not read do not push the readable \
            ones out; only when there is none does the oldest decision go. Aggregate outcome counts are kept \
            separately until you clear history or uninstall.
            - For **Play the Audio Bible on connect** (from 0.7.94): the switch, and one place in the playlist, the \
            video heard last and how far into it. The next place replaces it; turning the switch off or Clear \
            history leaves it, and uninstalling removes it. While the switch is on, the logs note in fixed words \
            what it did, with the number of the playlist's video and the minute, and masked diagnostics can include \
            those lines.
            - Your skip list (from 0.6.10): the names of the stores you add from an offer's details, until you \
            remove them in Settings → Skipped stores or uninstall; Clear history leaves it, as it leaves your rules \
            other than your minimums, which from 0.6.54 it sets back to the typical ones. The stores read on recent \
            offers, for their details' Skip buttons, are kept only in the app's memory, never written to the \
            phone's storage or put in a report. The offers declined for the skip list keep the reason "on your skip \
            list" in the decision history, never the store's name, and the logs note only that a store was added or \
            removed and how many are on the list.
            - Your cost per mile (0.6.10 to 0.6.61): a whole number of cents, off unless you set it in Autopilot's \
            details. Only Autopilot's pay-first value moves used it; 0.6.62 removes those and deletes it the first \
            time it runs.
            - "Same store" notes (from 0.6.9): when an offer from one store (two orders from it included) comes \
            from the store of an offer declined in the last 30 minutes, both offers' lines in the decision history \
            note how many minutes apart they came and the other offer's pay. The store's name is read from Dasher's \
            screen and kept only in the app's memory for 30 minutes, never written to the phone's storage or put in \
            a report; the lines keep only the minutes and pay.
            - Up to 200 numeric wait-estimate records in a rolling 24-hour window, pruned when used: the \
            observation time, positively observed waiting duration and any observed offer's pay, miles, minutes, \
            stops and item count/applicability, used for the wait estimate and by Autopilot to estimate how often \
            offers arrive. These separate records contain no merchant names, screen text, addresses or coordinates \
            and are never included in reports or uploaded; Autopilot's log lines carry only the offer rate (offers \
            an hour) it works out from them. Only visible, unlocked, eligible waiting is measured; rejected-offer \
            handling counts only after a later recognized wait or standalone offer confirms it continued. Hidden, \
            unknown, delivery, locked, paused and stopped-service time is excluded. A restart does not resume an \
            old waiting timer. The estimate rechecks these numeric offers against your current rules and stays \
            unavailable until enough readable observations exist; old decision timestamps alone are not treated as \
            waiting time.
            - Two rolling logs of screen text, one for offers and the app's status and one for other dash screens. \
            Other screens are captured only during a dash or within ten minutes of a readable offer, and only when \
            positively recognized as offer, confirmation, idle, delivery or navigation screens. \
            Unrecognized/partial screens retain only a generic text-not-kept note. Each holds about what one report \
            carries, with a 24-hour retention window. Older entries are pruned during app use and when the logs are \
            read; files can remain while the app is stopped or a storage operation fails. Screens recognized as \
            payment, account or earnings pages are discarded; at most one line a minute records that a screen was \
            not kept. The logs also hold lines in fixed words, counts and times: how much reading cost Dasher (once \
            a minute), changes of the screen hold, a dash's end, setup steps, Autopilot's plans and bar changes, \
            and what Peek did, including Dasher's own screens after it opens (short class names, at most six per \
            launch), what a peek cost Dasher (counts of reads, nodes and slow fetches), the shapes of money labels \
            when pay could not be read (counts only, never amounts), how much of the screen Dasher had when it was \
            resized, what happened to Dasher's own notification tap and to an offer that arrived while the phone \
            was locked, and what became of the daily count (sent, refused with the service's status code, or \
            waiting to retry) and when its switch changed, never its code.
            - A few latest states, in fixed words, for reports: Dasher's version and how its launcher screen \
            starts, the settings of Dasher's offer notification channel and the names of its notification's fields, \
            whether the touch watch could be put up, that Dasher reported an error after a decline, the last update \
            result and what last became of the daily count (sent, refused with the service's status code, or \
            waiting to retry). At most 12 are kept, each replaced when it changes, until Clear history; reports \
            carry those from the last day.
            - The app's last status line, with its date and time: what it last did or found, which can include the \
            last offer's figures (pay, miles, minutes, stops and item count) and the pay it required. The next \
            status replaces it; Clear history does not remove it.
            - The offer map, if it is on and location is allowed: up to 300 historical squares of about 2 km where \
            offers came in, each with its number of offers, their total and best pay, the pay and miles of those \
            whose miles were read, and when it last had one, with no age-based expiry; also the last offer's pay, \
            miles, minutes and stops and when it came, so one offer seen twice counts once, and a count of offers \
            that came with no location. The separate place-name cache holds at most 300 rounded positions, which \
            can include where you opened the app (the place the homepage names), also without age-based expiry; \
            older names are removed as others are used. Clear history or uninstalling removes all of it.
            - While you are dashing: whether a dash is on, when it started and was last seen (also on the phone's \
            since-boot clock with its boot number, so a changed clock cannot release an update held for a dash \
            early: an update the app finds by itself waits for the dash to end, from 0.7.53 for Dasher's wait for \
            offers with no order under way, or for 8 hours with nothing of a dash seen, Dasher not in front and the \
            screen off; from 0.7.95 also for Dasher's home screen from before a dash, or for 30 minutes with \
            nothing of a dash seen and Dasher not in front, unless the update asks you to accept its notice again), \
            when it ended and whether Dasher showed it paused; and the current route's pay, miles, time, stops and \
            observed item count/applicability, until Dasher shows the wait for offers, the dash's end or its home \
            screen, or you tap Forget on the homepage. A route is never used more than three hours after it was \
            observed; it is deleted the next time the app looks at it after that. For the screen hold, when \
            something of the dash was last seen is also kept in memory only.
            - One temporary record that prevents automatic taps on a possibly taken-over or automatically accepted \
            offer after a restart: numeric pay, miles, minutes, stops, observed item count/applicability, \
            countdown, and device uptime/boot number. It can suppress taps for at most two minutes; the app \
            discards it when it next checks an expired record, observes the offer ended, or you clear history. It \
            never restores permission to tap. One scanner-error category, without the error message or screen text, \
            is kept until the next service connection or Clear history.
            - A separate temporary automatic-Accept request record keeps only numeric offer facts and device \
            uptime/boot number, for up to two minutes. It only marks an automatic acceptance as automatic in your \
            history; it never proves acceptance or restores tap authority. Clear history removes it.
            - The state of updates: the version last advertised; when updates were last checked; a verified update \
            still waiting (its version name) and why it waits (a dash, Android's confirmation, or an installation \
            Android blocked); the version Android last did not install and Android's code for why (from 0.7.90; \
            also in a report's line on updates), when that was, whether it was tried once more (from 0.7.92), \
            whether Android had asked you to confirm it and the version a notification last asked you to install \
            (from 0.7.95); the newest version an "allow updates" notice was shown for; and the downloaded update \
            itself, until it installs, a newer one replaces it or it is no longer needed.
            - Setup progress on this phone: which of Android's pages setup opened, and why (to turn a switch on, or \
            off and on); which switch you were turning on when you left for Android's settings or App info (acted \
            on only within ten minutes); whether Android blocked a switch tried from setup, and whether restricted \
            settings were found allowed; whether setup's first steps are done, and whether Android was already \
            asked for alerts, for location from setup, and for location all the time. Also the one-time notes \
            already read: Peek's introduction, and the version whose "What is new" note was shown. Uninstalling \
            removes it.
            - Feedback waiting to send. A submission is saved on the phone before it is sent, so no signal or a \
            restart loses nothing: your words, your email if you added it for a reply, its category, and any masked \
            diagnostics or offer report that go with it. At most 5 submissions wait, each at most 7 days; one still \
            unsent after 7 days is discarded unsent. Each is deleted from the phone once the feedback service has \
            accepted it, or refused it for good.
            - The last 10 references of accepted submissions: the date, the short reference and whether it was \
            feedback, an offer report or diagnostics after a dash, so you can refer to them. Newer ones replace \
            older ones; uninstalling removes them.
            - For the anonymous daily count: whether **Send an anonymous daily count** is on; the last UTC day \
            whose count is done, with when it was done (also on the phone's since-boot clock with its boot number, \
            so setting the phone's date forward or back cannot send a second count the same day); that day's random \
            code until its count is done (only to retry it, and deleted the next time the app looks once its UTC \
            day is over); and whether the feedback service has ever accepted a count from this install. Numbers and \
            a yes or no; turning the switch off discards the day's code, and uninstalling removes all of it.
            - After the app stopped unexpectedly (a crash, or Android found it not responding), a short summary of \
            each stop in the last 24 hours: the kind of stop, the minute (UTC), whether the app was in front, and \
            where in the app's code it happened (the error's type and the top of its stack, or the top of the main \
            thread for a stop for not responding). Never an error's message, a trace's other text or anything read \
            from a screen. It is kept for 24 hours; Clear history removes it.
            - With **Share anonymous diagnostics** on: counts of the current dash's problems by fixed category, and \
            the masked read lines of up to six recent problems, until that dash's summary is queued. Turning the \
            option off or Clear history removes them. From 0.7.13, also Automate dash steps' latest 90 decisions, \
            as the facts described under What leaves the phone, in memory only.
            - Your Day, Night, System or Auto theme choice. Auto is the default for new choices; it calculates the \
            local sun cycle using only an existing permitted approximate location, without a network request or a \
            separate saved location. When none is available it uses a disclosed local-clock fallback: day from 6 am \
            to 6 pm. Existing explicit day/night choices are preserved. Also where you moved the filter tab over \
            Dasher, and whether one-time hints were shown.
            - While it has turned media or alarm sound down during a decline, the level to put back, so the sound \
            is restored even after a crash; it goes once the sound is back.
            - Your other switches (such as Peek, Auto-decline's seconds, the offer map and the sound turn-down), \
            which notice you accepted and when, and small flags about what it has already done (one-time cleanups, \
            the paused reminder), as numbers and fixed words.
            - During Peek, the previous app's identifier and launcher component stay only in memory. They are \
            cleared when Peek ends without a return, when a return fails, or after the return check (up to 1.5 \
            seconds after returning), with one exception. When Peek leaves Dasher up, or a card's tap opens Dasher, \
            from a navigation app, that app's identifier and launcher component stay in memory for the Back to map \
            button until it has shown for 12 seconds, the offer did not end within 90 seconds, an offer is \
            accepted, a delivery starts, the phone locks or the screen goes off, another app comes in front, you \
            tap it, auto-decline is paused, or screen reading stops. A peek held for the unlock keeps them at most \
            60 seconds. An offer kept for the unlock holds no app at all: only its notification's key and post \
            time, the store name it shows and its card, in memory until the next unlock (looked at then only if its \
            notification is still up and at most 40 seconds old), or until you tap one of the app's cards, a newer \
            offer takes its place or screen reading stops. The previous app's identity is never saved or sent; Peek \
            and Back to map logs describe only the kind of previous app, such as a navigation app or the home \
            screen. Its screen text is never kept.

            Item counts on shopping offers are kept only as offer figures; no rule uses them. An unread declared \
            count stays unknown; no quantity is inferred from product names, unique-item counts, stops or orders. \
            These numeric item facts can appear in the reports and diagnostics you choose to send, like the other \
            offer figures.

            The historical 0.5.0 migration deleted the old learned minimums and the held hand-decline record from \
            the phone the first time it ran: what older versions' adaptive minimum learned from offers you accepted \
            or declined (their pay and rates, and when learning was on or reset), the record of offers you declined \
            by hand, and the retired rules (per stop, per item, the hotspot distance, the minimums percentage and \
            score by area), after building per stop and the minimums percentage into your minimums. Until you close \
            the one-time note about this change, a summary of it (your old and new minimums, as numbers) stays with \
            your rules. Decisions an older version recorded keep the reasons and notes they were recorded with, \
            which can name an amount its adaptive minimum had learned (such as "must match best accepted \
            $0.45/min"), until newer decisions replace them or you clear history; like the rest of the history, \
            they can go in a report you share or send. Log lines it wrote about what it learned age out with the \
            logs within 24 hours.

            Decision and confirmation lines take priority over repeated scan timings within the existing log \
            limits. Reports include numeric counts of discarded log lines, so missing evidence is visible. Atomic \
            history writes keep a recovery copy only while replacing the same bounded history.

            Screen text is masked before it is kept: customer names, your own name, street addresses, city, state \
            and ZIP lines, apartment numbers, phone numbers, email addresses, delivery instructions, card numbers \
            and their security codes/expiry/PIN, and streets in navigation become [name], [address], [phone], \
            [email], [instructions], [card] and [street]. Store names, offer figures, buttons and shopping items \
            stay. Offers are judged from what is on screen; only what is kept is masked. Click diagnostics retain \
            the control shape and action category, never its text labels.

            Masking is pattern-based and can miss unfamiliar wording. It is not a guarantee of anonymity or removal \
            of every personal detail. Review what you send with Preview first. What you type in feedback, including \
            notes about a selected offer, is not masked; do not include customer, payment or account details. \
            Diagnostics and offer reports waiting to send are masked again with the current rules immediately \
            before sending.

            Versions before 0.5.0 could connect to GitHub and file problem reports and diagnostics there, as issues \
            in the project's GitHub repository (<https://github.com/Dillxn/dasher-offer-filter>). That repository \
            is public, so what was filed there could be read by anyone; earlier versions of this text wrongly \
            called it private. This version sends nothing to GitHub. The first time it runs, it deletes any stored \
            GitHub connection, its history, the old report queue and its scheduled jobs, once. A one-time privacy \
            cleanup also clears older diagnostic logs if it has not already completed on this installation. Neither \
            cleanup can remove copies that were already sent.

            Android backup is turned off for this app, so none of this goes into your phone's cloud backup.

            ## Autopilot and your acceptance rate

            Autopilot is on by default (from 0.6.2, and turned on once then for earlier installs) until you turn it \
            off. It uses your decision history, the wait-estimate records above and the acceptance rate Dasher \
            shows to set its bar between 10% and 100% of your minimums (from 0.6.62; between 10% and 150% from \
            0.6.32, and 50% to 150% before): with pay first it stays at 100% unless fewer than one in five recent \
            offers would pass, and with an acceptance-rate goal it is the highest bar at which enough of them would \
            pass; from 0.6.64 it is never above the bar your own accepts set. It never writes your minimums. From \
            0.6.29 to 0.6.61 it also kept independent working minimums set by your accepts, held its bar at an \
            accepted offer's score or above an offer you declined for 24 offers, and kept a 7-day copy of your \
            accepts for that hold; 0.6.62 deletes the working minimums, any pending update and the kept accepts the \
            first time it runs and keeps none of them again. Its earlier growth of saved minimums ended in 0.6.21.

            - What is kept. Only the latest acceptance-rate reading: a whole percent, when Dasher showed it, and \
            the offer it was shown for as a numeric fingerprint (pay in cents, miles, minutes, stops and, for \
            shopping offers, the item count). It is kept whether Autopilot is on or off. A reading older than 7 \
            days is never used or sent: it is deleted the next time the app looks at it (when you open the app, \
            Autopilot plans or a report is built), and until then stays on the phone unused. A percentage counts \
            only when exactly one stands beside acceptance-rate wording on Dasher's decline question; no text of \
            the question is kept with it.
            - Dasher's Ratings page (from 0.6.60), whether Autopilot is on or off: the latest overall rating, the \
            rating bar's highest mark, your acceptance rate and its points (and their most), when it was shown, \
            Dasher's acceptance-rate bands (each band's percentages and points) once its acceptance-rate page is \
            shown, and up to 20 pairs of an acceptance rate and the points Dasher gave it. The acceptance rate on \
            that page also counts as a reading of Dasher's, as above. A Ratings reading older than 30 days is \
            deleted the next time the app looks at it. Reach Platinum works out from these the acceptance rate the \
            top tier needs and aims 2 points above it. Numbers only.
            - When Dasher says declining an offer does not lower your acceptance rate, that offer's line in the \
            decision history is marked so, and Autopilot leaves that offer out of its acceptance-rate count (unless \
            Dasher says so of most of your recent declines, which Autopilot then takes as Dasher's general \
            wording).
            - Autopilot also keeps a note of its last change (time, old and new bar, a fixed reason), from 0.6.40 \
            its last 40 changes of the bar for the chart's bar line (each its time, old and new bar, a fixed reason \
            and whether a hold ended), when the bar last rose, a pending reason for its next change (a fixed word, \
            such as that you turned it on) when it last noted that Dasher's "does not lower" wording looked \
            general, and when you last changed your goal or rules, and, while it is on, its working figures: \
            whether it is recovering toward your goal, a correction of at most 10 points and, for that correction, \
            the acceptance rate it carried forward from Dasher's reading at its last checkpoint (replaced after 25 \
            more counted offers, and dropped when you change the goal or turn Autopilot off or on). All of this is \
            numbers and fixed words, never screen text.
            - Before 0.6.62, the offers you accepted yourself while Autopilot was on (from 0.6.19): for each, its \
            pay in cents, miles, minutes, stops and item count, and when you accepted it, at most 100, each for 7 \
            days, for the accepted-score hold. 0.6.62 deletes them and keeps none. They never left the phone, not \
            even in a report.
            - Before 0.6.62, independent working minimums (from 0.6.29): at most three exact numeric rate pairs, \
            the latest acceptance's time and the bar it set, from 0.6.31 that acceptance's total pay, and a pending \
            copy of a confirmed update waiting for the safe point. 0.6.62 deletes them the first time it runs. The \
            latest 200 decision snapshots still retain the exact adjustments used for their original decision until \
            normal eviction, Clear history or uninstall; they stayed local and were not included in reports, \
            automatic summaries or the timing study.
            - If Autopilot raised your minimums before 0.6.21, the app keeps a note of that last growth: when, by \
            how much, how many offers on how many days it rested on, your minimums and Autopilot's bar before and \
            after, and whether its note on the homepage (with Undo) is still waiting. Undo removes it; tapping OK \
            keeps it for Autopilot's details. Numbers only.
            - The 24-hour logs note each new reading, from 0.6.60 each new Ratings reading (overall rating, the \
            bar's highest mark, acceptance rate and points, whether the bands were read, and the rate and goal \
            worked out), and Autopilot's plans with the acceptance rate and the offer rate (offers an hour) they \
            count with, as numbers, and the Undo of such a growth (your minimums before and after); as for other \
            recognized screens, they can also hold the decline question's masked words with its percentage.
            - Where it goes. Your acceptance rate leaves the phone only in a report you share (**Export \
            diagnostics**), in masked diagnostics sent with feedback (with **Share anonymous diagnostics** on, or \
            in the report offered after a stop), and in **Feedback about a selected offer**, which sends \
            Autopilot's state and the acceptance rate it counts with (with Reach Platinum, the goal it works to and \
            the acceptance-rate points it says Platinum needs). It is never in the summary after each dash: that \
            summary carries Autopilot's bar and why it changed (never your acceptance rate), so a reason such as \
            "acceptance rate below your goal" can show it was below your goal, never what it was. The fingerprint \
            kept with a reading never leaves the phone. The mark that declining an offer does not lower your \
            acceptance rate is part of that offer's history line and goes with it in Export diagnostics, the \
            diagnostics sent with feedback and the summary after each dash; feedback about a selected offer leaves \
            it out.
            - Clear history removes the reading, the Ratings reading and its bands and pairs, Autopilot's working \
            figures, its last-change note and its kept changes, the note of its last growth (and with it the Undo) \
            and its other notes above. Your rules and Autopilot's settings stay.

            Acceptance learning adds no new recipient or automatic-sharing choice. Existing diagnostics can include \
            scoring mode, learning on/off and the recorded score kind, alongside observed offer figures and \
            per-decision required pay, and fixed-word lines saying whether each of your accepts changed your \
            minimums and, if not, why (no amounts). Undo records of your minimums are not sent. The offer timing \
            study continues to exclude minimum amounts and learner evidence.

            """;

    private static final String PRIVACY_TEXT_3 = """
            ## What leaves the phone, and when

            **Feedback & help** in Settings is the single reporting screen. Under **About**, choose General \
            feedback or a recent offer. **Send feedback** on an offer's ticket opens the same screen with that \
            offer selected; setup and stop notices also open it. The preview, Send action, submission status and \
            last ten references are shared. Each selection keeps the scope below. **Export diagnostics** is an \
            optional diagnostic export inside this screen and does not submit the feedback draft.

            - Update checks. The app asks its public update server (dash-offer-filter-build.onrender.com, hosted by \
            Render) for the latest version and downloads it. No account is required. These requests carry ordinary \
            internet connection metadata such as your IP address and the app's own request information, but no \
            offer history.
            - **General feedback in Feedback**, only when you tap Send: the category you pick, what you type (at \
            most 4,000 characters), from 0.8.5 your email address if you add it for a reply (optional, empty unless \
            you type one, and sent as the message's last line), and the app's version. With **Share anonymous \
            diagnostics** on (from 0.6.34; before, each submission chose with Attach masked diagnostics), it also \
            sends the masked diagnostic report with the offer timing study's section: the Android version and phone \
            maker, the app's readiness, settings and last status line, the offer map's counts (never a position), \
            your current rules and Autopilot's state, including the latest acceptance-rate reading, the decision \
            history, the state of updates, the latest states, the bounded masked logs described above and any \
            recent stop summary. Long diagnostics go in at most 4 parts; Preview shows exactly what will be sent. \
            With the switch off, it sends only your words, your email if you added it, the category and the app's \
            version, and the dialog says which.
            - **Feedback about a selected offer**, only when you tap Send: what went wrong (Misread, Wrong decline, \
            Wrong accept or Other), your optional note, from 0.8.5 your email address if you add it for a reply, \
            and that offer's report: its figures, decision and outcome, the bar it was judged at, its masked read \
            lines (with every word that is not offer vocabulary reduced to its shape), your current rules and \
            Autopilot's state (on or off, goal, bar, mode and last change, and the acceptance rate it counts with: \
            Dasher's latest, carried forward, or its own estimate), the app's and Android's versions (not the \
            phone's maker) and the minute it was decided. With Autopilot's state go whether it is recovering toward \
            your goal, its correction and, for Dasher's own reading, how many minutes ago Dasher showed it. The \
            dialog says what is sent; tapping Send is your choice to send it.
            - **Share anonymous diagnostics**, only if you turn it on in Settings or with the switch at the end of \
            the notice, "Share anonymous diagnostics (helps fix it for your phone)" (from 0.6.18; from 0.6.20 it \
            shows your current choice, and accepting the notice leaves the option as that switch is left). From \
            0.6.34 this one switch covers the summary after each dash, the diagnostics with feedback you send \
            (above) and the offer timing study, which were three choices before. It covers more than any of them \
            did, so the update to 0.6.34 turns it off for everyone, whatever was chosen before, and no update turns \
            it on. After each dash ends (Dasher shows the dash ended, you end it in Dasher with its End dash, or \
            nothing of the dash was seen for 30 minutes), it sends one masked summary of at most 30,000 characters: \
            the app and Android version and phone maker; how long the dash lasted (to the nearest 5 minutes) and \
            how it ended; your switches and which rules are set, and whether screen reading, background offers and \
            alerts were ready; from 0.7.57, where the app's updates stand: its status line, the newest version seen \
            and how many minutes ago it checked; Autopilot's bar and why it changed (never your acceptance rate); \
            from 0.6.68, your best accept's share of your minimums, a percent; counts of offers by result, action \
            and outcome; unreadable offers; declines still showing, by stage; decline-error recoveries; automatic \
            accepts not sent, and why; the types of screen-read and notification errors with the place in the app's \
            code where they happened; how Dasher's window was laid out; what Peek did, by fixed category; from \
            0.6.88, what Automate dash steps and customer messages did, in fixed words (a step sent, not sent and \
            why, held while the screen was off, a stacked delivery's next pickup), never a name, a message or a \
            place; that dash's decisions, with times counted from the dash's start; masked log lines only around \
            those problems (from 0.6.88, also around a dash step that went wrong; from 0.6.98, around every dash \
            step) (from 0.6.48 copied, on the phone, with that dash's counts once each problem's moment has passed, \
            so they are not lost as the log rotates; they go when the summary is sent or discarded, or you clear \
            history); any recent stop summary; and the offer timing study's rows for that dash. Never coordinates, \
            place names, or an install or device identifier. From 0.6.56 it also sends one about a minute and a \
            half after an offer whose pay was not read (on Dasher's screen, or seen only in Dasher's notification), \
            and from 0.6.63 after an offer you accepted that did not set your minimums when it should have, \
            covering the dash so far with the masked log lines around such offers, at most one every ten minutes; \
            the summary at the dash's end then covers the rest. From 0.6.96 it also sends one about a minute after \
            Automate dash steps or a customer message step acts (sent, not sent, an arrival), covering the dash so \
            far in the same form, at most one every ten minutes, while the dash goes on; its log lines include, in \
            fixed words and rounded distances, why GPS has not yet placed you at the store (never a coordinate or a \
            place). From 0.7.72 it also notes, for two minutes after a drop-off, which of Dasher's controls you \
            tapped (its kind, Dasher's own code name for it, its place on the screen and Dasher's own words, others \
            masked) and the class names of Dasher's screens that opened. From 0.7.13 each summary also lists up to \
            90 of Automate dash steps' latest decisions, so they can be run again to find a mistake: when (from the \
            dash's start), the kind of screen Dasher showed, yes-or-no facts (such as at the store, stacked, a \
            customer's name shown or not, a message sent, GPS shows you parked), how long ago each happened, your \
            distance from the store to the nearest 10 meters, your speed in whole meters per second, and what was \
            chosen; never a name, a store, a message, screen text or a coordinate. From 0.8.2 it also says, when \
            your touch stops one of those steps, that you touched the screen (never where), what kind of input \
            Android called it, how long that was after the app's own last action and your last tap in Dasher, and \
            whether the keyboard was up; when Dasher's directions close, after which tap (Dasher's own words, \
            others masked) and how far you were from the store and the customer, to the nearest 10 meters; and, \
            when the store's address could not be read, only how its lines are written (where letters, numbers and \
            punctuation stand), never a word or number of it. At most forty a day (twelve before 0.6.96, three \
            before 0.6.56). Turning it off discards summaries not yet sent and the timing study's data.
            - After a crash or a stop for not responding: with **Share anonymous diagnostics** on, the stop's \
            summary goes with the next summary after a dash. Otherwise the homepage shows "{app} stopped \
            unexpectedly last time" with Send feedback, which opens the same Feedback screen with the stop selected \
            and Bug chosen; that report sends the masked diagnostics, the stop's summary among them, for it only, \
            and nothing is sent unless you tap Send.
            - Where feedback goes. All of the above go only to the project's own feedback service, a Supabase Edge \
            Function reached through Cloudflare. Every submission carries a fresh random token, used only to tie \
            its parts together and store each once; it is new for each submission and not tied to your phone. The \
            service stores each part as sent, with its kind, category, app version, whether it came from the app or \
            the website, and when it arrived: beyond what you type yourself, an email for a reply included, no \
            account, name, email, IP address, user agent, install or device identifier. To limit how often one \
            network can send, it counts recent submissions under a one-way value made with a secret key from the \
            network's address and the date, so the value changes every day; the address itself is not stored. \
            Rate-limit counts older than two days are deleted as new submissions arrive. Cloudflare and Supabase \
            necessarily receive ordinary connection metadata, such as your IP address, while handling a request and \
            may keep infrastructure logs under their own policies. The developer can see the request logs Supabase \
            keeps for the project, which can record each request's IP address and the app or browser that sent it, \
            for as long as Supabase keeps them. So this is not a guarantee of anonymity.
            - Submissions are kept on the feedback service for 90 days, then deleted. The developer reads them, and \
            may use AI systems (Anthropic's Claude or OpenAI's ChatGPT/Codex) to investigate problems with them. A \
            submission does not guarantee review or a fix.
            - Your email for a reply (from 0.8.5, optional): it is used only to answer that feedback, by email from \
            the developer, and is deleted from the feedback service with it after 90 days; an answer sent to you, \
            and your mail back, stay in the developer's mailbox as ordinary email does. Feedback with your email is \
            not anonymous, and masked diagnostics sent with it are then tied to that address. Leave it empty to \
            stay anonymous.
            - Waiting and retrying. If the phone is offline, the service is busy or too many submissions came from \
            your network recently, a submission waits on the phone (see above) and Android sends it later, once a \
            network is available; the app also sends what waits when it next opens. Nothing is sent unless the \
            current notice is accepted, and an after-dash summary only while Share anonymous diagnostics is still \
            on; both are checked again before every part.
            - **Send an anonymous daily count**, on unless you turn it off in Settings (on by default from 0.6.3, \
            for new installs and installs updating alike). Once a UTC day at most, and only after you accept the \
            current notice, the app sends the same feedback service one count, so the developer can see how many \
            people use the app. It carries only: that it is the app's daily count; the app's version name and \
            number; whether it would be this install's first count (it says so until the service has accepted one, \
            so the totals can tell new installs from ones counted before; reinstalling, or clearing the app's data, \
            starts over); and a random code made new for each UTC day. The code is sent again only to retry that \
            day's count, so a retry is not counted twice; the next day's count has a new one, so no two days' \
            counts can be tied together by it. Nothing else goes with it: no offers, rules, history, logs or \
            message, and no account, device, Android version, phone maker, language, time zone or install or device \
            identifier. If the phone is offline or the service is unavailable, the count is tried again later that \
            day with the same code; if the service refuses it (its earlier version refuses every count), it is not \
            sent again until the next UTC day. Turning the switch off stops it and discards that day's code; if \
            that day's count was already tried, turning it back on sends nothing more until the next UTC day, since \
            the first try may have arrived.
            - The **Download** link. The Download link on offerfilter.org's install page, and the one on the update \
            server's own page, go first to the same feedback service, which counts one download and at once sends \
            your browser on to the app's file on the update server. The count says only that the app was \
            downloaded. The service reads your browser's description (its user agent) and whether the request was \
            made ahead of a tap only to leave out link previews, search robots and prefetches, and never keeps \
            either. The page sets no cookie and stores nothing in your browser for it, and the download goes ahead \
            whether or not the count is stored. Like any web request it carries your browser's ordinary request \
            information (such as your IP address, the browser and the page's address), which Cloudflare and \
            Supabase receive as described above.
            - How counts are kept. The feedback service keeps counts as daily totals: for each UTC day, how many \
            daily counts came for each app version and how many of those were an install's first, and how many \
            downloads came. A total carries no IP address, user agent, code, network value or identifier, so it \
            cannot tell one phone or person from another. Totals are deleted after 400 days. Each counted code is \
            kept with its day and nothing else, for at most 2 days, only so a retried count is counted once. To \
            count one network's downloads once a day, and to stop counting more than 50 daily counts from one \
            network in a day (many phones can share one address), the service keeps, under the same day-keyed \
            one-way network value the feedback rate limit uses, whether that network's download was counted today \
            and how many daily counts came from it today, and deletes this once the day is over; no table records \
            which network sent which code. It counts at most 20,000 a day in all. Cloudflare and Supabase receive \
            each count's ordinary connection metadata, as described under Where feedback goes.
            - **Export diagnostics** inside Feedback, only when you tap it, hands a masked report to the app you \
            choose: readiness, settings, recent decisions and masked logs, with the latest acceptance-rate reading. \
            Older decisions can be omitted to fit Android's sharing limit. From there, that app handles the copy \
            under its own privacy practices.
            - Place names. To name the squares on the map and the place you are in, the app asks Android's own \
            place lookup (Google's servers on most phones) about positions rounded to about half a kilometre, the \
            phone's own approximate position among them, once while a position remains cached. An evicted or \
            cleared position may be looked up again. Nothing about your offers goes with them.
            - Delivery destination lookups (from 0.6.81), only while optional Customer delivery messages is turned \
            on during an active delivery: when Dasher shows a pickup or customer street address (from 0.7.30 also \
            the store's address on the offer you accepted, from 0.7.33 as soon as a delivery screen follows that \
            offer), the app may ask Android's own geocoder (Google's servers on most phones), biased to a roughly \
            50 km box around your current position, for that address's coordinates strictly in memory so it can \
            show your distance to the destination and avoid premature drop-off prompts. No customer name, order \
            items or message text is sent, and the address and coordinates are never saved on the phone.
            - Navigation, only when you tap it. Opening an offer area hands that historical area's center \
            coordinates to your chosen Maps or Waze app, or to Google Maps in a browser. Gas and gas-price choices \
            hand a search phrase to the map provider. A Back to map tap opens your navigation app the way its own \
            icon does. The receiving app or website handles the request under its own privacy practices; these \
            actions do not upload your offer history or establish your arrival.
            - The Audio Bible playlist (from 0.7.94), only while **Play the Audio Bible on connect** is on: when \
            you connect something to listen on, the app opens the YouTube app with a link to the playlist's video \
            and the second to start at. YouTube handles it, and what you watch, under its own terms and privacy \
            policy. {app} itself makes no request for it.
            - The setup guide, only when you tap it in Feedback & help (Help in Settings before 0.6.86): your \
            browser opens the install and setup page on offerfilter.org, and that website receives the ordinary \
            information any web request carries.
            - The Jesus Loves You signature at the end of Settings, only when you tap it: your browser opens \
            jesuslovesyou.xyz, and that website receives the ordinary information any web request carries. The app \
            sends nothing with the tap.
            - Tips. The Cash App, Venmo and PayPal links open only when you tap them; the app sends nothing for \
            them and counts nothing.
            - Web and email addresses in these texts open in your browser or email app only when you tap them.

            Render, Cloudflare, Supabase, Google, Anthropic and OpenAI, and the email services that carry a message \
            you send to the privacy contact below, handle what reaches them under their own terms and privacy \
            policies. Copies you deliberately share through another app are controlled by that app and recipient.

            ## What it never collects

            The app does not request your DoorDash password, contacts, photos, messages or payment details; it does \
            not request precise location unless you turn on optional Customer delivery messages and allow precise \
            location. Accessibility can expose unrelated text when Dasher displays it; recognized payment, account \
            and earnings screens are discarded, and the masking described above is applied before diagnostic text \
            is saved.

            ## Your choices

            - Turn off **Peek at background offers** in Settings to stop automatic temporary opens of Dasher. Peek \
            requires an unlocked, quiet phone (an offer that arrived while it was locked is looked at only just \
            after you unlock, within 40 seconds of it) and skips when its checks find typing, a call, \
            microphone/camera use, split or floating windows, a pinned or unrecognized app, or another conflicting \
            action. Its checks depend on what Android exposes; they are not a safety guarantee.
            - During an active dash, with auto-decline on and a rule set, the screen is kept from timing out \
            whatever app is in front, but only while something of the dash was seen in the last 15 minutes or \
            Dasher shows it, and never with battery saver on or the battery at 20% or less and not charging. It \
            never wakes or unlocks the phone, and the power button still turns the screen off; pausing auto-decline \
            ends the hold. Peek pauses while your phone is locked.
            - The scoring mode (Area by default, or Strict) is the word in the radar's middle on the homepage, \
            whose How offers are judged also holds Undo last change (from 0.6.68; before, Learned minimums, from \
            the radar's Learn button, now removed with its switch). Neither turns on Share anonymous diagnostics or \
            its timing study.
            - Autopilot is on by default; turning it off from its chip on the homepage judges offers at a bar of \
            100% again (your best accept from 0.6.68; before, exactly your minimums). The acceptance-rate reading \
            is kept whether or not Autopilot is on; Clear history removes it. Autopilot never writes your minimums; \
            with acceptance learning on, an offer you accept yourself sets them, with Undo.
            - Clear history (Settings → History & places, from 0.6.86) removes the decisions, both logs and the \
            latest states, the observed-wait records, the offer map and cached place names, the temporary \
            restart/error records above, stop summaries, the current dash's problem counts and after-dash summaries \
            not yet sent, plus Autopilot's acceptance-rate reading, its working figures, its last-change note, the \
            note of its last growth and its other notes, the learner deduplication record and the Undo of your \
            minimums. Raised saved minima remain settings. Lookups and wait-record writes already in progress \
            cannot restore cleared history. Feedback and offer reports you sent and that still wait to go stay \
            until they are sent or 7 days pass. Your rules, Autopilot's settings and the app's last status line \
            (which can show the last offer's figures until the next status replaces it) remain.
            - Feedback and offer reports leave only after you tap Send. With **Share anonymous diagnostics** off, \
            general feedback sends only your words, your email if you add it, the category and the app's version; a \
            selected offer or the report offered after a stop keeps its disclosed scope above.
            - **Share anonymous diagnostics** is off unless you turn it on, and you can turn it off at any time: \
            summaries not yet sent and the timing study's data go with it.
            - **Play the Audio Bible on connect** is off unless you turn it on in Settings; off, the app reads \
            nothing of what YouTube or any other app plays.
            - **Send an anonymous daily count** is on unless you turn it off in Settings; off, the app sends no \
            count. Counts already made stay in the service's daily totals, which cannot tell which phone sent them, \
            until those are deleted after 400 days.
            - Uninstalling removes the app's local data, including submissions still waiting and the kept \
            references. It does not remove submissions the feedback service already received, the daily totals \
            counts went into, or copies you deliberately shared through another app.

            ## Help and privacy contact

            Use **Feedback & help** in Settings, or the feedback form on offerfilter.org, for non-sensitive \
            feedback without creating an account. Do not type customer, payment, account or other sensitive \
            details. Add your email there if you want a reply. If you need to refer to an earlier submission, keep \
            the short reference shown after it is accepted; Settings' feedback dialog lists the last ten.

            For privacy, data-deletion and security requests only, email privacy@offerfilter.org. Unlike feedback, \
            email is not anonymous: the developer sees your address and uses it only to answer you. Your message \
            passes through your own email provider and the email services that deliver mail for offerfilter.org to \
            the developer. Feedback carries no name or account, and no email unless you add one, so to ask about a \
            submission you sent, include its reference; without it the developer may be unable to tell which \
            anonymous submission is yours. Send everything else as anonymous feedback.

            The project's public issue tracker is suitable only for public, non-sensitive development discussion; \
            posts there are public. Do not attach diagnostic reports, customer details, payment or account \
            information, addresses, screenshots containing personal information, or tokens.

            ## Children

            {app} is not for anyone under 18.

            ## Changes

            When this text changes in substance, the app shows its notice again before it reads anything more or \
            sends feedback or its daily count. From 0.7.94, a new optional feature that starts off is instead \
            explained in its own confirmation, and reads nothing for it until you turn it on there.
            """;

    private static final String PRIVACY_TEXT = String.join("", PRIVACY_TEXT_1, PRIVACY_TEXT_2, PRIVACY_TEXT_3);

    private static final String LICENSE_TEXT = """
            MIT License

            Copyright (c) 2026 Dillxn

            Permission is hereby granted, free of charge, to any person obtaining a copy
            of this software and associated documentation files (the "Software"), to deal
            in the Software without restriction, including without limitation the rights
            to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
            copies of the Software, and to permit persons to whom the Software is
            furnished to do so, subject to the following conditions:

            The above copyright notice and this permission notice shall be included in
            all copies or substantial portions of the Software.

            THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
            IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
            FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
            AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
            LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
            OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
            THE SOFTWARE.
            """;

    private LegalTexts() {}
}
