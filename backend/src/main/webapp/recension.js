(() => {
  const params = new URLSearchParams(window.location.search);
  const type = (params.get("type") || "").trim().toUpperCase();
  const key = params.get("k") || "";
  const form = document.getElementById("review-form");
  const title = document.getElementById("review-title");
  const intro = document.getElementById("review-intro");
  const performance = document.getElementById("review-performance");
  const message = document.getElementById("review-message");
  const success = document.getElementById("review-success");
  const successLink = document.getElementById("review-success-link");
  const comment = document.getElementById("review-comment");
  const characterCount = document.getElementById("review-character-count");
  const imageInput = document.getElementById("review-image");
  const imageName = document.getElementById("review-image-name");
  const imagePreview = document.getElementById("review-image-preview");
  const submitButton = document.getElementById("review-submit");
  const ratingInputs = [...document.querySelectorAll('input[name="rating"]')];
  let target = null;
  let previewUrl = null;

  function showMessage(text, kind) {
    message.textContent = text;
    message.className = "review-form-message is-" + kind;
    message.hidden = false;
  }

  function localDay() {
    const now = new Date();
    return now.getFullYear() + "-" + String(now.getMonth() + 1).padStart(2, "0")
      + "-" + String(now.getDate()).padStart(2, "0");
  }

  function updateStars() {
    const selected = Number(ratingInputs.find((input) => input.checked)?.value || 0);
    ratingInputs.forEach((input) => {
      input.closest(".rating-star").classList.toggle("is-selected", Number(input.value) <= selected);
    });
  }

  function setTargetDetails(data) {
    target = data;
    if (type === "FOOD") {
      title.textContent = "Hur smakade maten?";
      intro.textContent = "Dela gärna vad du tyckte om måltiden.";
      performance.hidden = true;
      return;
    }

    const band = data.bandName || "kvällens musik";
    title.textContent = "Hur var kvällen med " + band + "?";
    intro.textContent = data.description || "Dela gärna din upplevelse av kvällens musik.";
    const startsAt = data.startsAt ? data.startsAt.replace("T", " · ") : "";
    performance.textContent = band + (startsAt ? " · " + startsAt : "");
    performance.hidden = false;
    successLink.href = "index.xhtml#entertainment";
  }

  async function loadTarget() {
    if ((type !== "FOOD" && type !== "MUSIC") || !key) {
      form.hidden = true;
      showMessage("Länken är ogiltig. Be personalen om en ny QR-kod.", "error");
      return;
    }

    title.textContent = type === "FOOD" ? "Hur smakade maten?" : "Lämna en recension";
    successLink.href = type === "FOOD" ? "index.xhtml#food-reviews" : "index.xhtml#entertainment";

    const storageKey = "restaurant-review-" + type + "-" + localDay();
    try {
      if (window.localStorage.getItem(storageKey)) {
        form.hidden = true;
        showMessage("Du har redan skickat en recension av " +
          (type === "FOOD" ? "maten" : "musiken") + " idag. Tack!", "info");
        return;
      }
    } catch (error) {
      // The form remains available when browser storage is disabled.
    }

    try {
      const query = new URLSearchParams({ type, k: key });
      const response = await fetch("api/public/review-target?" + query.toString(), {
        headers: { "Accept": "application/json" }
      });
      const data = await response.json().catch(() => ({}));
      if (!response.ok) {
        throw new Error(data.error || "Recensionslänken kunde inte kontrolleras.");
      }

      setTargetDetails(data);
      if (type === "MUSIC" && !data.acceptingReviews) {
        form.hidden = true;
        showMessage("Recensioner för kvällens musik kan skickas från en timme före spelningen till 24 timmar efteråt.", "info");
        return;
      }
      form.hidden = false;
    } catch (error) {
      form.hidden = true;
      showMessage(error.message || "Recensionslänken kunde inte öppnas. Försök igen senare.", "error");
    }
  }

  ratingInputs.forEach((input) => input.addEventListener("change", updateStars));

  comment.addEventListener("input", () => {
    characterCount.textContent = comment.value.length + " / 500";
  });

  imageInput.addEventListener("change", () => {
    const file = imageInput.files && imageInput.files[0];
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
      previewUrl = null;
    }
    imagePreview.hidden = true;

    if (!file) {
      imageName.textContent = "Välj en bild";
      return;
    }
    imageName.textContent = file.name;
    previewUrl = URL.createObjectURL(file);
    imagePreview.src = previewUrl;
    imagePreview.hidden = false;
  });

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    message.hidden = true;
    if (!form.reportValidity()) {
      return;
    }

    const file = imageInput.files && imageInput.files[0];
    if (file) {
      const acceptedType = file.type === "image/jpeg" || file.type === "image/png";
      const acceptedName = /\.(jpe?g|png)$/i.test(file.name);
      if ((!acceptedType && !acceptedName) || file.size > 5 * 1024 * 1024) {
        showMessage("Välj en JPEG- eller PNG-bild som är högst 5 MB.", "error");
        return;
      }
    }

    const payload = new FormData();
    payload.append("type", type);
    payload.append("k", key);
    payload.append("rating", String(ratingInputs.find((input) => input.checked).value));
    payload.append("comment", comment.value);
    payload.append("name", document.getElementById("review-name").value);
    payload.append("website", document.getElementById("review-website").value);
    if (file) {
      payload.append("image", file, file.name);
    }

    submitButton.disabled = true;
    submitButton.textContent = "SKICKAR…";
    try {
      const response = await fetch("api/public/reviews", { method: "POST", body: payload });
      const data = await response.json().catch(() => ({}));
      if (!response.ok) {
        throw new Error(data.error || "Recensionen kunde inte skickas. Försök igen.");
      }

      try {
        window.localStorage.setItem("restaurant-review-" + type + "-" + localDay(), "sent");
      } catch (error) {
        // The server still enforces its daily limit if browser storage is disabled.
      }
      form.hidden = true;
      message.hidden = true;
      success.hidden = false;
      successLink.href = type === "FOOD" ? "index.xhtml#food-reviews" : "index.xhtml#entertainment";
      success.scrollIntoView({ behavior: "smooth", block: "center" });
    } catch (error) {
      showMessage(error.message || "Recensionen kunde inte skickas. Försök igen.", "error");
      submitButton.disabled = false;
      submitButton.textContent = "SKICKA RECENSION";
    }
  });

  loadTarget();
})();
