# Market and competitors – NewEra POS

Team D · Software Engineering · BUAA · Release (W16) · Owner: Avni

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-28 | Avni | Market, three competitors with their price and what they lack, and the points for the pitch |
| 0.2 | 2026-12-28 | Avni | Shopify POS added (it is on slide 10 of the pitch); offline mode of Lightspeed |

This page is for the investment pitch. Prices are the public list prices in US dollars, as found on 28 Dec 2026 (sources at the end); taxes and card fees are not included.

## 1. Our market

NewEra POS is for **small stores that sell and also rent equipment**: outdoor and sports shops, bike and kayak shops, ski shops, tool and party shops. They have one store with a few registers, a cashier and a store manager.

These stores need two things that a normal retail POS does not give together:

- **Selling**: sales, returns, cash, card and check, stock and receipts.
- **Renting**: each item has its own serial number, a rental period, a due date, a deposit, a return at any register, late fees and damage.

Today they usually pay for a retail POS **and** a second rental program, or they write rentals on paper.

## 2. Four competitors

Square, Lightspeed and Shopify are the three on slide 10 of the pitch; Loyverse is the free option.

| | Square for Retail | Lightspeed Retail | Shopify POS | Loyverse POS |
|---|---|---|---|---|
| **For whom** | Small and medium stores, very popular in the US | Retail stores, also with several locations | Stores that also sell online | Very small stores, cafés and restaurants |
| **Price** | Free plan $0 per month; Plus $49 and Premium $149 per month; card fees on every payment | Basic $109, Core $179, Plus $339 per month (one register each; less if paid per year); more registers cost extra | A Shopify plan (Basic $39 per month, $29 if paid per year) plus POS Pro $89 per month for each store | Free; paid add-ons such as advanced inventory €25 per month per store and employee management €5 per month per employee |
| **Rentals** | Not built in. A rental needs an app from another company (for example Rentrax or EZRentOut); a deposit is set up as a separate item by hand | Only a workaround: a rental is a non-inventory item (no rental time) or a quote; full rental needs another module | Not checked | No rental feature |
| **Serial number per rented item, due date, overdue check** | Only with the other app | Only with another module | Not checked | No |
| **When the internet is down** | Offline card payments are kept on the device and must be sent within 24 hours (72 hours at most), or they are lost; some features do not work offline | Offline mode built into the register app (it starts after two minutes without internet) | Not checked | Not checked |

## 3. What they lack, and what NewEra POS gives

1. **Sell and rent in one register, with no extra program.** In NewEra POS the cashier sells, takes returns, rents and takes rentals back on the same screens (UC1 to UC5). Square and Lightspeed need a second rental product, which means a second price and a second system to learn.
2. **Rentals done right.** Each rented item has its serial number, a period of 1, 3 or 7 days, a due date and a deposit that is not taxed. A customer with an overdue rental cannot rent again. A rental can be returned at any register, with late fees and damage checked, and the deposit is paid back. In Square, the deposit is an extra item that the cashier adds by hand.
3. **The register keeps working.** Each register has its own database. When the store database, the Tax Calculator or the Payment Service is not available, the cashier can still sell and rent (cash, default tax rate marked to be corrected, item held on the register), and everything is sent later. Square's offline payments are kept for 24 hours at most and some features stop offline.
4. **Control for the store manager.** Cash differences, refunds that need approval, sessions to review and the reorder list are in the POS, not in a separate program.

## 4. What competitors do better (to be honest in the pitch)

- They are mature products with card readers, real payment processing, online stores, apps and 24/7 support.
- Loyverse and Square have a free plan.
- NewEra POS 1.0 has simulated external systems (stubs behind adapters) and no online store yet (release notes, known limitations).

## 5. Points for the pitch

- **Our customer:** a small store that sells and rents. Today it pays for a POS and a rental program, or it uses paper for rentals.
- **Our message:** one POS for selling **and** renting, that keeps working when the network does not.
- **Price comparison:** a store with Lightspeed Retail pays at least $109 per month and with Shopify POS Pro $39 + $89, before any rental module; with Square, rentals need another company's app. NewEra POS gives rentals in the same product.

## Sources

- Square for Retail plans (Square Help Center): https://squareup.com/help/us/en/article/6357-square-for-retail-pricing
- Square fees and plan prices 2026 (NerdWallet): https://www.nerdwallet.com/business/software/learn/square-fees
- Square offline payments time limits: https://squareup.com/help/us/en/article/5095
- Square and Rentrax (rental app for Square): https://squareup.com/us/en/app-marketplace/app/rentrax
- Square community, feature request for rentals: https://community.squareup.com/t5/Feature-Requests/Feature-Request-Rental-Scheduling-Equipment-Tracking-amp-Website/idi-p/841286
- Square community, deposit for a rental business: https://community.squareup.com/t5/Troubleshooting/Best-way-to-set-up-a-Security-Deposit-for-a-rental-business/m-p/737262
- Lightspeed Retail pricing (Capterra Canada): https://www.capterra.ca/software/120491/lightspeed-retail
- Lightspeed Retail, managing rentals: https://retail-support.lightspeedhq.com/hc/en-us/articles/228842127-Managing-rentals
- Lightspeed Retail extra registers (Merchant Maverick): https://www.merchantmaverick.com/reviews/lightspeed-retail-review/
- Lightspeed Retail, offline mode: https://x-series-support.lightspeedhq.com/hc/articles/25534272395163
- Shopify POS pricing: https://shopify.com/pos/pricing and https://koronapos.com/blog/shopify-pos-pricing/
- Loyverse pricing: https://loyverse.com/en-us/pricing and https://loyverse.com/llms.txt
