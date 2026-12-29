// MongoDB runs this by itself, once, when its disk is still empty.
// Registration gives every new user the role CUSTOMER, so it must exist.
db = db.getSiblingDB("user");
db.claim.insertMany([{ claimName: "CUSTOMER" }, { claimName: "ADMIN" }]);
