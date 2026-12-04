(() => {
  const form = document.getElementById("admin-login-form");

  form.addEventListener("submit", (event) => {
    event.preventDefault();
    window.location.href = "admin.xhtml";
  });
})();
