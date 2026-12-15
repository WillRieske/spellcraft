# The Inventing Table: the kids' guide

<!-- organize-docs: pinned -->

This is the short, easy version. It tells you the main things the Inventing Table does. The idea is Liam's. For
every rule and number, see the full plan: [`2026-11-22-inventing-table-design.md`](2026-11-22-inventing-table-design.md).

## What is it?

The **Inventing Table** is a block. You use it to make your very own item, one that nobody has ever made
before. Your item is called an **invention**. You get to name it, too.

## Making the table

Put a **crafting table**, an **anvil** and an **enchanting table** in the crafting grid. Any order works.

To pick the table back up, break it. An axe breaks it fastest. If TNT blows it up, it might be lost.

## How to invent something

Right-click the table. A screen opens with three tabs: **Parts**, **Numbers** and **Settings**.

1. **Pick a kind.** This is what your invention does (see the table below).
2. **Put in two items.** They are called **parts**.
   - The **shape part** decides what your invention looks like.
   - The **power part** decides what it does and how strong it starts.
3. **Make it stronger,** if you want. Raise its numbers and give it more uses.
4. **Type a name.** No two inventions can have the same name.
5. **Click your invention** to take it. You pay, and it is yours.

Both parts get used up. They are what your invention is made of.

Here is an example. Pick **melee**. Put in a stick as the shape and a netherite sword as the power. You get
something that looks like a stick but hits like a netherite sword!

If something is missing, a line on the screen tells you what, like "Put in a power part." or "That name is
taken."

## A tour of the screen

| Tab | What is on it |
|---|---|
| **Parts** | The kind buttons, the slot for the shape part and the slot for the power part |
| **Numbers** | Your invention's numbers, each with a `<` button, a `>` button and the price of the next step |
| **Settings** | The box where you type how many uses it gets. It shows "Starts at" and the number it starts with |

Every tab also shows the **name box** (up to 32 letters), the **cost**, the line that tells you what is
missing, and the **result slot**. Shift-click the result to send it straight to your inventory.

If you shift-click items in from your inventory, the first one goes to the shape slot and the second one goes
to the power slot. So shift-click the shape first!

If you close the screen before you take your invention, your two parts come back to you. Nothing is lost.

## The three kinds

| Kind | What you do with it | Its power part |
|---|---|---|
| **Melee** | Hit things with it, like a sword | Anything |
| **Tool** | Dig and mine with it, like a pickaxe | Must be a tool |
| **Food** | Eat it | Must be a food |

A tool invention mines what its power part mines. A food invention keeps the power part's eating sound and
any special effects (a golden apple's, for example).

If you change the kind, all the numbers go back to the start. Your name and your uses stay.

## The numbers

On the **Numbers** tab you can raise your invention's numbers with the `>` button. The `<` button takes a
step back.

| Kind | Numbers you can raise |
|---|---|
| Melee | Damage, attack speed |
| Tool | Damage, mining speed |
| Food | Hunger, saturation (how long the food keeps you full) |

Each number starts where the power part starts. Each step adds **one quarter** of that start. Every number
has a top. When you get there, the screen says "max" and `>` stops working.

**An example.** A netherite sword does 8 damage. One quarter of 8 is 2, so each damage step adds 2:

| Steps | Damage | That step costs | Total so far |
|---|---|---|---|
| 1 | 10 | 1 emerald | 1 emerald |
| 2 | 12 | 2 emeralds | 3 emeralds |
| 3 | 14 | 4 emeralds | 7 emeralds |
| 4 | 16 | 8 emeralds | 15 emeralds |

Ten steps would cost 1,023 emeralds! A few steps are cheap; lots of steps get very expensive.

## Uses

Every invention has a number of **uses**. One hit, one block mined or one bite takes one use. When the uses
run out, the invention breaks, just like a worn-out sword. You can see the uses left in the bar under it.

Your invention starts with as many uses as its power part. If the power part never wears out (like bread
or a stick), it starts with 16. On the **Settings** tab you can type a bigger number. Type `oo` (two letter
o's, like the infinity sign) for uses that never run out.

**An example.** An iron pickaxe has 250 uses. One quarter of 250 is about 63, so each netherite ingot adds
about 63 uses. For 500 uses you need 4 ingots.

## What it costs

| To get this | You pay |
|---|---|
| Bigger numbers | **Emeralds.** Each step costs double the one before: 1, 2, 4, 8, 16, and so on |
| More uses | **Netherite ingots.** One ingot for each extra quarter of the starting uses |
| Uses that never run out | **128 netherite ingots** |

Blocks of emerald count too, and the table gives you change.

The cost shows on the screen. It turns red when you cannot pay yet: get more, or take a few steps back.

Players in creative mode and operators pay nothing. The cost says "Free". They still use up the two parts.

## Looking at your invention

Your invention looks like its shape part with its power part drawn on top of it, both at the same size.
Hold your mouse over it to see its name, who invented it, its kind, and what it is made of, like "Stick
with Netherite Sword".

## The book of inventions

Every invention is written into one big **book of inventions**. All the worlds on the same computer share it.
So once you name an invention "Sword Slinger", nobody can use that name again, in any of your worlds.

- When you invent something, everyone on the server sees "**\<your name\> invented the \<its name\>!**"
- Want another one of your own invention? Set up the table the same way and type the same name. The screen
  says "You invented this. Taking it makes another copy." You pay again and get another copy.
- Each player can make up to 50 inventions, and the book holds up to 1000. This stops one player from
  filling the whole book.

## Taking an invention out of the book

Only the owner of the world or server can do this. In a single-player or LAN world that is the person who
started it; on a server it is the server console. Type:

`/inventions remove "Sword Slinger" confirm`

The name is free again. Inventions that players already hold keep working.

## Things to know

- **Once you take an invention, it cannot be changed.** An anvil, a grindstone and the crafting grid will
  not work on it. So pick your name carefully!
- In creative mode, a melee invention will not break blocks when you swing it, just like a sword.

## Coming later

These are planned but not in the game yet:

1. **Enchantments**, paid for with XP, going much higher than normal
2. **Ranged** inventions that shoot (no arrows needed), like Liam's crossbow that shoots netherite swords
3. **Thrown** inventions, like a trident
4. **Special ammo**: TNT that explodes, the Warden's sonic boom, spawn eggs, potions and more
5. **The Book of Inventions** item, the challenge **Making something new**, and `/inventions give`
6. After that: crafting recipes for inventions, invented blocks, armor, villager trades and animations
