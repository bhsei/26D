# Investment Pitch – NewEra POS

Team D · Software Engineering · BUAA · Product launch, Wed 30 Dec 2026, 19:00

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-28 | Alfonso | Story of the pitch, opening video, demo with the videos of Yasmine and Haifa, competitors, slides and script with the time of each part |

The pitch sells NewEra POS to two audiences at once: **investors**, who want to know why it will sell, and **the people who will use it**, store owners and cashiers, who want to know what it does for them. It is not a report of our work. The slides are `investment_pitch.pptx`, beside this document.

> ⚠️ **Still open:**
> - **Who plays the opening scene and who says each part.** The speakers below are a suggestion.
> - **Market and competitors (Avni):** slide 10 has empty cells.
> - **Price and the ask:** slides 11 and 14 have a proposal that the team must confirm.

## 1. The pitch in one sentence

**NewEra POS is the register for stores that sell and rent: sales, returns, rentals and late fees on one screen, and it keeps selling when the network is down.**

## 2. Time

15 minutes in total: about 12:30 of pitch and 2:30 for questions. Nothing is acted or shown live: the opening and the demo are videos inside the slides.

| Part | Slides | Time | Speaker (suggestion) |
|---|---|---|---|
| Opening video | 1 | 0:30 | (video, no speaker) |
| The product in one sentence | 2 | 0:20 | Alfonso |
| The problem | 3 | 1:00 | Alfonso |
| What it does | 4 | 0:50 | Haifa |
| Demo video: a sale and a return | 5 | 2:20 | Yasmine |
| A kayak back late | 6 | 0:45 | Yasmine |
| Demo video: the cashier session and the store manager | 7 | 1:50 | Haifa |
| It never stops | 8 | 1:00 | Josué |
| You can trust it | 9 | 0:50 | Borja |
| Who it is for, competitors | 10 | 0:50 | Avni |
| How we earn money | 11 | 0:40 | Alfonso |
| What comes next | 12 | 0:35 | Borja |
| The team | 13 | 0:30 | Alfonso |
| The ask and the close | 14 | 0:40 | Alfonso |
| Questions | 15 | 2:30 | Everyone |

## 3. Opening video

The first 30 seconds decide whether the room listens, and there are people in the room who are not students. So the pitch starts with a video of 30 seconds and not with a slide: `opening_scene.mp4`, inside slide 1. It has no sound, so the room reads it.

1. **"Saturday, 10:00"**: a store that sells and rents outdoor equipment.
2. **Today:** a customer wants a tent and a kayak for the weekend. The cashier types the tent into the register and the kayak into a notebook, and checks the deposit by hand. Then the register shows *server not responding*: "Can you come back later?" The customer leaves: **LOST SALE**.
3. **"Same store. Same Saturday. Same server down."**
4. **With NewEra POS:** tent, kayak and deposit on one screen; *server down · saved*; the customer pays by card.
5. **"The queue keeps moving."** NewEra POS, the register for stores that sell and rent.

## 4. Slides and script

The script is short on purpose: some speakers read it word for word. About 110 words a minute.

### Slide 1 · Opening video (0:30)
Click on the video and let it play. Nobody speaks.

### Slide 2 · NewEra POS (0:20)
"This is NewEra POS: the register for stores that sell and rent. Sales, returns, rentals and late fees, on one screen. And it keeps selling when the network is down."

### Slide 3 · The problem (1:00)
"Think of a bike shop, a ski shop, a store for camping or for tools. They sell, and they also rent. Today they use a normal register for the sales, and a notebook or a spreadsheet for the rentals. That has three problems. First, two systems: the cashier types everything twice, and the stock is never right. Second, the deposits and the late fees are counted by hand, so there are mistakes and arguments with customers. Third, when the network or the server goes down, the register stops, and on a Saturday that is a queue of lost sales."

### Slide 4 · What it does (0:50)
"NewEra POS does five things on one register. It sells, with cash, card or check. It takes returns, and the refund goes back the same way the customer paid. It rents, with the deposit and the due date. It takes the rented item back, and it computes the late fee alone. And it opens and closes the day of the cashier, with the cash counted and checked. The store manager gets the reorder list and approves the exceptions."

### Slide 5 · Demo video: a sale and a return (2:20)
"Let us show you. This is the real NewEra POS, with our demo store." Click on the video; it has its own voice-over (2:08).

### Slide 6 · A kayak back late (0:45)
"And this is what a rental store needs. A kayak comes back two days late. We type the serial number, and the POS finds the rental, sees that it is two days late, and computes the late fee with its tax. The customer gets 45,87 euros back from the deposit of 100. No calculator, no argument."

### Slide 7 · Demo video: the cashier session and the store manager (1:50)
"Now the start and the end of the day, and the store manager." Click on the video; it has its own voice-over (1:39).

### Slide 8 · It never stops (1:00)
"What makes NewEra POS different is what happens when things go wrong. Every register has its own database. When the network or the store server is down, the register keeps selling and renting, and it sends everything later, in order. When the card service does not answer, the cashier sees it at once and takes another payment, and nothing is lost. And a refund is never paid twice: the POS checks every return with the store, so the same item cannot be returned at two registers. For a store, that means no queue and no lost money on the worst day."

### Slide 9 · You can trust it (0:50)
"We tested it like a product. 599 automated tests run on every change, on a clean machine, with the real store database. We wrote 379 test cases from the requirements, and none fails. The tests found 9 defects, and all of them are fixed. Every employee logs in with a PIN, and the store manager approves the risky actions: a price change, a cash refund, a damaged item."

### Slide 10 · Who it is for (0:50)
"Our first customers are the small and medium stores that sell and rent: outdoor, bikes, ski, tools, events. They can buy a good POS today: Square, Lightspeed or Shopify, from 49 to 109 dollars a month for each store. But these are made for selling. The rental, with its deposit and its late fee, stays in the notebook. NewEra POS puts the sale and the rental on the same screen."

### Slide 11 · How we earn money (0:40)
"We earn money with a monthly subscription for each register, with the updates and the support included. The first stores start with a free pilot of three months, so a store pays only when the POS works for it. And a set-up payment covers the import of the catalog and the connection to the payment provider."

### Slide 12 · What comes next (0:35)
"Version 1.0 runs with simulated payment and accounting systems. The next release connects a real payment provider and the store's accounting, prints every field on the rental receipt, and runs on a tablet at the counter."

### Slide 13 · The team (0:30)
"We are six engineers from different countries. Between us: requirements, design, full-stack code, security and testing. In sixteen weeks we took NewEra POS from an idea to a tested product."

### Slide 14 · The ask (0:40)
"So here is our ask. To stores: three pilot stores for the spring, free for three months. To investors: the money to connect the first real payment provider and to run those pilots. Next Saturday at 10:00, the server may go down again. With NewEra POS, the queue keeps moving. Thank you."

### Slide 15 · Questions (2:30)
Everyone answers in their own part.

## 5. Material

| What | File | Who |
|---|---|---|
| Opening video, 30 s, no sound | `opening_scene.mp4` | Alfonso |
| Demo video of a sale and a return, 2:08 | `demo_sale_return.mp4` | Yasmine |
| Demo video of the cashier session and the store manager, 1:39 | `demo_session_manager.mp4` | Haifa |
| Competitors and their prices (slide 10) | Square for Retail, Lightspeed Retail and Shopify POS pricing pages, December 2026 | Alfonso · ⚠️ Avni checks them |
| Rehearsal with the clock | | Everyone, Tue 29 Dec, 20:00 |
