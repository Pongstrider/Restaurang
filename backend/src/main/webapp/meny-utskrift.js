(() => {
  // QR-koderna hämtas med adminens token (samma flik som adminsidan).
  // Saknas token skrivs menyn ut utan QR-koder i stället för att logga ut.
  const token = sessionStorage.getItem("admin_token");

  async function loadQr(type) {
    const response = await fetch("api/admin/review-qr.png?type=" + type, {
      headers: { Authorization: "Bearer " + token, Accept: "image/png" }
    });
    if (!response.ok) throw new Error("QR-koden kunde inte hämtas (" + response.status + ").");
    return URL.createObjectURL(await response.blob());
  }

  async function showQrCodes() {
    if (!token) return;
    try {
      const [food, music] = await Promise.all([loadQr("FOOD"), loadQr("MUSIC")]);
      document.querySelectorAll("img.qr-food").forEach((img) => { img.src = food; });
      document.querySelectorAll("img.qr-music").forEach((img) => { img.src = music; });
      document.querySelectorAll(".qr-footer").forEach((footer) => { footer.hidden = false; });
    } catch (error) {
      console.warn(error.message);
    }
  }

  const ready = showQrCodes();
  document.getElementById("print-menu").addEventListener("click", async () => {
    await ready;
    window.print();
  });
})();
