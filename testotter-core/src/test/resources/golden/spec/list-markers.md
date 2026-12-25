---
testotter: 1
level: unit
subject: com.acme.cart.Cart
---
## CART-001 Adding an item updates the total
- Given an empty cart
* When an item for 5 EUR is added
+ then the total is 5 EUR
1. And the item count is 1
2) But no discount is applied
- A list item that is not a step
