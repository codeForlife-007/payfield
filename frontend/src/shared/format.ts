export const money = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
});
export const today = new Date().toLocaleDateString("sv-SE");
