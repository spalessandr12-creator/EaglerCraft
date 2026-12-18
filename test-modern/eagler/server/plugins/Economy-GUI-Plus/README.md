# Economy GUI+

This guide is also copied to the plugin data folder as `README.md` when the server starts. Edit `config.yml` and `shop.yml` in that folder, then run `/ecoadmin reload` to apply changes. Starting and maximum balances require a restart. Invalid configuration is rejected and the previous settings remain active.

## Starter shop

`shop.yml` contains the starter categories, items and prices. The setting at the top controls whether that bundled catalog appears in the shop:

```yaml
pre-installed-prices: on
```

Set it to `off` to hide the bundled categories and items. Add your own shop under `custom-categories:`; those categories stay active whether the starter catalog is on or off. Reload after editing.

Prices are decimal currency amounts with up to two decimal places. They apply per product bundle; `amount` sets how many items the bundle contains. Use `-1` to disable buying or selling. Example:

```yaml
custom-categories:
  building:
    display-name: '&eBuilding'
    icon: STONE
    permission: ''
    items:
      stone:
        type: item
        material: STONE
        amount: 16
        display-name: '&f16 Stone'
        buy-price: '32.00'
        sell-price: '8.00'
```

Leave a category or product `permission` blank (`''`) for no additional restriction. To lock a category, set a permission such as `eco.shop.vip`; players still need `eco.shop`. Products may have their own permission too. Selling shop products also requires `eco.sell`.

`sell-prices:` in `shop.yml` sets generic per-item prices for `/sell`, `/sellgui` and `/worth`. A value of `0` disables selling that material. Product sell prices also supply generic prices for plain items unless overridden here.

## Selling and item bonuses

In `config.yml`, `selling.enabled` controls selling. Enchanted and customized items are protected by default. Enable `selling.allow-enchanted` or `selling.allow-components` to allow those items. Existing multipliers are under `pricing`.

Flat bonuses are added per item after multipliers. Enchantment keys use the enchantment name followed by its level:

```yaml
selling:
  allow-enchanted: true
pricing:
  component-bonuses:
    enchantment:
      protection4: '100.00'
```

With this example, an item carrying Protection IV receives an additional $100.00 in sell value. Bonuses apply to generic selling and worth calculations.

## Bounties

- `/bounty <player> <amount>` places a funded bounty. The amount is taken from your balance and held until claimed.
- `/bounty top` lists active bounties.
- The player who kills the target receives the bounty. Both commands require `eco.bounty`.

## Formatting and permissions

Messages, item names and menu text accept legacy ampersand codes: `&l` bold, `&r` reset, `&k` obfuscated, and the standard color codes. Change the message prefix and message text under `messages:` in `config.yml`.

Permissions can be assigned through your permissions plugin. Main command permissions include `eco.shop`, `eco.sell`, `eco.worth`, `eco.bounty`, and `eco.admin`. Use `/eco` for the command list.