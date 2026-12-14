(() => {
  const form = document.getElementById("admin-login-form");
  const usernameInput = document.getElementById("admin-username");
  const passwordInput = document.getElementById("admin-password");

  let errorEl = document.querySelector(".admin-login-error");
  if (!errorEl) {
    errorEl = document.createElement("p");
    errorEl.className = "admin-login-error";
    errorEl.style.cssText = "color:#a64b4b;margin:12px 0 0;font-size:14px;";
    form.appendChild(errorEl);
  }

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    errorEl.textContent = "";

    const email = usernameInput.value.trim();
    const password = passwordInput.value;

    if (!email || !password) {
      errorEl.textContent = "Fyll i både e-post och lösenord.";
      return;
    }

    try {
      const res = await fetch("api/auth/admin-login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password })
      });

      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        errorEl.textContent = data.error || "Fel e-post eller lösenord.";
        return;
      }

      const data = await res.json();
      sessionStorage.setItem("admin_token", data.token);
      sessionStorage.setItem("admin_role", data.employee.role || "");
      sessionStorage.setItem("admin_name", data.employee.name || "");

      if (data.employee.role !== "ADMIN" && data.employee.role !== "MANAGER") {
        errorEl.textContent = "Bara restaurangansvariga kan logga in här.";
        sessionStorage.clear();
        return;
      }

      window.location.href = "admin.xhtml";
    } catch (err) {
      errorEl.textContent = "Kunde inte nå servern. Försök igen.";
    }
  });
})();
