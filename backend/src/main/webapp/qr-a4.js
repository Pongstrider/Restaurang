(() => {
  const token = sessionStorage.getItem("admin_token");
  if (!token) {
    window.location.replace("admin-login.xhtml");
    return;
  }

  const content = document.getElementById("qr-print-content");
  const error = document.getElementById("qr-error");

  async function loadQr(type, imageId, urlId) {
    const response = await fetch("api/admin/review-qr.png?type=" + type, {
      headers: {
        Authorization: "Bearer " + token,
        Accept: "image/png, application/json"
      }
    });
    if (response.status === 401 || response.status === 403) {
      sessionStorage.removeItem("admin_token");
      window.location.replace("admin-login.xhtml");
      throw new Error("Logga in som administratör för att visa QR-koderna.");
    }
    if (!response.ok) {
      let message = "QR-koden kunde inte hämtas.";
      try {
        message = (await response.json()).error || message;
      } catch (_) {}
      throw new Error(message);
    }

    const image = document.getElementById(imageId);
    image.src = URL.createObjectURL(await response.blob());
    const address = response.headers.get("X-Review-Url") || "";
    document.getElementById(urlId).textContent = address;
  }

  Promise.all([
    loadQr("FOOD", "food-qr", "food-url"),
    loadQr("MUSIC", "music-qr", "music-url")
  ]).then(() => {
    content.hidden = false;
  }).catch((failure) => {
    error.textContent = failure.message || "QR-koderna kunde inte hämtas.";
    error.hidden = false;
  });

  document.getElementById("print-qr").addEventListener("click", () => window.print());
})();
