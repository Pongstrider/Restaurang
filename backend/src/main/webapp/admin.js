(() => {
  const navButtons = [...document.querySelectorAll("[data-admin-view]")];
  const views = [...document.querySelectorAll("[data-view]")];
  const savedDishes = [
    { name: "Grillad entrecôte", minutes: 25 },
    { name: "Svamprisotto", minutes: 30 },
    { name: "Hummersoppa", minutes: 20 },
    { name: "Ugnsbakad lax", minutes: 25 },
    { name: "Crème brûlée", minutes: 15 },
    { name: "Oxfilé med rödvinssås", minutes: 30 },
    { name: "Rostad blomkål", minutes: 20 }
  ];
  const dinnerCategories = [
    { name: "Förrätter", items: [] },
    { name: "Varmrätter", items: ["Grillad entrecôte", "Svamprisotto"] },
    { name: "Efterrätter", items: [] }
  ];
  const lunchDishes = [
    { title: "Dagens lunch", dish: "Grillad entrecôte" },
    { title: "Vegetarisk", dish: "Svamprisotto" }
  ];
  const stock = [
    { name: "Mjölk", value: "25.30" }, { name: "Kött", value: "2.90" },
    { name: "Potatis", value: "18" }, { name: "Tomater", value: "6" },
    { name: "Gul lök", value: "8" }
  ];
  const shopping = [
    { name: "Mjölk", value: "20" }, { name: "Kött", value: "3" },
    { name: "Tomater", value: "4" }, { name: "Ägg", value: "30" }
  ];
  const usage = [
    { name: "Mjölk", value: "40 l" }, { name: "Kött", value: "4 kg" },
    { name: "Potatis", value: "12 kg" }, { name: "Tomater", value: "8 kg" },
    { name: "Gul lök", value: "5 kg" }, { name: "Ägg", value: "40 st" }
  ];
  const performances = [
    { date: "5 dec 2026", day: "Lördag · 19:00", name: "The Midnight Quartet" },
    { date: "9 dec 2026", day: "Onsdag · 19:00", name: "Northern Lights" },
    { date: "25 dec 2026", day: "Fredag · 19:00", name: "Blue Note Trio" }
  ];
  const reviews = ["Fantastisk musik och mysig atmosfär!", "Vi kommer definitivt tillbaka."];
  const dialog = document.getElementById("admin-dialog");
  const dialogForm = document.getElementById("admin-dialog-form");
  const dialogInput = document.getElementById("dialog-input");
  const dialogTitle = document.getElementById("dialog-title");
  const dialogLabel = document.getElementById("dialog-label");
  let dialogAction = null;
  let menuType = "dinner";
  let selectedDay = "Ons 2";
  let week = 49;

  function showStatus(id, message) {
    const status = document.getElementById(id);
    status.textContent = message;
    status.hidden = false;
  }

  function renderSavedDishes() {
    const container = document.getElementById("saved-dishes");
    container.replaceChildren(...savedDishes.map((dish) => {
      const row = document.createElement("div");
      row.className = "dish-entry";
      const details = document.createElement("span");
      details.append(document.createTextNode(dish.name));
      if (dish.minutes) {
        const time = document.createElement("small");
        time.textContent = `${dish.minutes} min`;
        details.append(time);
      }
      const add = document.createElement("button");
      add.type = "button";
      add.className = "icon-button";
      add.textContent = "+";
      add.setAttribute("aria-label", `Lägg till ${dish.name}`);
      add.addEventListener("click", () => addDishToMenu(dish.name));
      row.append(details, add);
      return row;
    }));
  }

  function renderCategories() {
    const container = document.getElementById("dish-categories");
    container.replaceChildren(...dinnerCategories.map((category) => {
      const section = document.createElement("section");
      section.className = "dish-category";
      const title = document.createElement("h3");
      title.textContent = category.name;
      section.append(title);
      if (category.items.length) {
        const list = document.createElement("div");
        list.className = "dish-category-items";
        category.items.forEach((name) => {
          const row = document.createElement("div");
          row.className = "category-dish";
          const label = document.createElement("span");
          label.textContent = name;
          const remove = document.createElement("button");
          remove.type = "button";
          remove.textContent = "−";
          remove.setAttribute("aria-label", `Ta bort ${name}`);
          remove.addEventListener("click", () => {
            category.items = category.items.filter((item) => item !== name);
            renderCategories();
          });
          row.append(label, remove);
          list.append(row);
        });
        section.append(list);
      }
      return section;
    }));
  }

  function addDishToMenu(name) {
    const category = dinnerCategories.find((item) => item.name === "Varmrätter");
    if (!category.items.includes(name)) {
      category.items.push(name);
      renderCategories();
    }
  }

  function renderLunchDishes() {
    const container = document.getElementById("lunch-dishes");
    container.replaceChildren(...lunchDishes.map((item, index) => {
      const row = document.createElement("div");
      row.className = "lunch-dish-entry";
      const text = document.createElement("span");
      const title = document.createElement("strong");
      title.textContent = item.title;
      const dish = document.createElement("small");
      dish.textContent = item.dish;
      text.append(title, dish);
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "icon-button";
      remove.textContent = "−";
      remove.setAttribute("aria-label", `Ta bort ${item.dish}`);
      remove.addEventListener("click", () => {
        lunchDishes.splice(index, 1);
        renderLunchDishes();
      });
      row.append(text, remove);
      return row;
    }));
  }

  function renderInventory(listId, items) {
    const container = document.getElementById(listId);
    container.replaceChildren(...items.map((item) => {
      const row = document.createElement("div");
      row.className = "inventory-row";
      const name = document.createElement("span");
      name.textContent = item.name;
      const decrease = document.createElement("button");
      decrease.type = "button";
      decrease.className = "icon-button";
      decrease.textContent = "−";
      decrease.setAttribute("aria-label", `Minska ${item.name}`);
      const value = document.createElement("input");
      value.value = item.value;
      value.setAttribute("aria-label", `${item.name}, antal`);
      value.addEventListener("input", () => { item.value = value.value; });
      const increase = document.createElement("button");
      increase.type = "button";
      increase.className = "icon-button";
      increase.textContent = "+";
      increase.setAttribute("aria-label", `Öka ${item.name}`);
      const change = (amount) => {
        const parsed = Number(item.value);
        if (Number.isFinite(parsed)) {
          item.value = String(Math.max(0, parsed + amount));
          value.value = item.value;
        }
      };
      decrease.addEventListener("click", () => change(-1));
      increase.addEventListener("click", () => change(1));
      row.append(name, decrease, value, increase);
      return row;
    }));
  }

  function renderUsage() {
    const container = document.getElementById("usage-grid");
    container.replaceChildren(...usage.map((item) => {
      const card = document.createElement("div");
      card.className = "usage-item";
      const name = document.createElement("small");
      name.textContent = item.name;
      const value = document.createElement("strong");
      value.textContent = item.value;
      card.append(name, value);
      return card;
    }));
  }

  function renderPerformances() {
    const container = document.getElementById("performances");
    container.replaceChildren(...performances.map((performance, index) => {
      const row = document.createElement("article");
      row.className = "performance-row";
      const date = document.createElement("div");
      date.className = "performance-date";
      const dateText = document.createElement("span");
      dateText.textContent = performance.date;
      const day = document.createElement("small");
      day.textContent = performance.day;
      date.append(dateText, day);
      const name = document.createElement("span");
      name.textContent = performance.name;
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button";
      edit.textContent = "Redigera";
      edit.addEventListener("click", () => openDialog(
        "Redigera uppträdande",
        "Bandets namn",
        performance.name,
        (value) => { performance.name = value; renderPerformances(); }
      ));
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", () => {
        performances.splice(index, 1);
        renderPerformances();
      });
      row.append(date, name, edit, remove);
      return row;
    }));
  }

  function renderReviews() {
    const container = document.getElementById("reviews");
    container.replaceChildren(...reviews.map((review, index) => {
      const row = document.createElement("div");
      row.className = "review-row";
      const text = document.createElement("span");
      text.textContent = review;
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", () => {
        reviews.splice(index, 1);
        renderReviews();
      });
      row.append(text, remove);
      return row;
    }));
  }

  function openDialog(title, label, value, action) {
    dialogTitle.textContent = title;
    dialogLabel.textContent = label;
    dialogInput.value = value || "";
    dialogAction = action;
    dialog.showModal();
    dialogInput.focus();
  }

  navButtons.forEach((button) => {
    button.addEventListener("click", () => {
      navButtons.forEach((item) => item.classList.toggle("is-active", item === button));
      views.forEach((view) => {
        const active = view.dataset.view === button.dataset.adminView;
        view.hidden = !active;
        view.classList.toggle("is-visible", active);
      });
    });
  });

  document.querySelectorAll("[data-menu-type]").forEach((button) => {
    button.addEventListener("click", () => {
      menuType = button.dataset.menuType;
      document.querySelectorAll("[data-menu-type]").forEach((tab) => {
        const selected = tab === button;
        tab.classList.toggle("is-selected", selected);
        tab.setAttribute("aria-selected", String(selected));
      });
      const lunch = menuType === "lunch";
      document.querySelector(".lunch-week-selector").hidden = !lunch;
      document.querySelector(".dish-categories").hidden = lunch;
      document.getElementById("lunch-menu-content").hidden = !lunch;
      document.getElementById("add-lunch-dish").hidden = !lunch;
      document.getElementById("dinner-actions").hidden = lunch;
      document.getElementById("lunch-actions").hidden = !lunch;
      document.getElementById("active-menu-title").textContent = lunch
        ? `Lunch · ${selectedDay}`
        : "Middagsmeny · À la carte";
    });
  });

  document.querySelectorAll(".week-days button").forEach((button) => {
    button.addEventListener("click", () => {
      selectedDay = button.textContent;
      document.querySelectorAll(".week-days button").forEach((day) => {
        day.classList.toggle("is-selected", day === button);
      });
      document.getElementById("active-menu-title").textContent = `Lunch · ${selectedDay}`;
    });
  });

  document.getElementById("create-dish").addEventListener("click", () => {
    openDialog("Skapa ny rätt", "Rättens namn", "", (name) => {
      savedDishes.push({ name, minutes: 25 });
      renderSavedDishes();
    });
  });

  document.getElementById("add-lunch-dish").addEventListener("click", () => {
    openDialog("Lägg till lunchrätt", "Rättens namn", "", (name) => {
      lunchDishes.push({ title: "Dagens lunch", dish: name });
      renderLunchDishes();
    });
  });

  document.getElementById("preview-dinner").addEventListener("click", () => {
    showStatus("menu-status", "Förhandsvisning av middagsmenyn är redo.");
  });
  document.getElementById("preview-lunch").addEventListener("click", () => {
    showStatus("menu-status", `Förhandsvisning för ${selectedDay} är redo.`);
  });
  ["publish-menu", "publish-dinner"].forEach((id) => {
    document.getElementById(id).addEventListener("click", () => {
      showStatus("menu-status", `Menyn har publicerats lokalt (${menuType === "lunch" ? "lunch" : "middag"}).`);
    });
  });

  document.getElementById("previous-week").addEventListener("click", () => {
    week -= 1;
    document.getElementById("schedule-week").textContent = `Vecka ${week} · Arbetspass`;
  });
  document.getElementById("next-week").addEventListener("click", () => {
    week += 1;
    document.getElementById("schedule-week").textContent = `Vecka ${week} · Arbetspass`;
  });

  const schedule = [
    { day: "Mån", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Tis", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Ons", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Tor", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Fre", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Lör", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Sön", shifts: ["Dagpass", "Kvällspass"] }
  ];

  document.getElementById("schedule-grid").replaceChildren(...schedule.map(({ day, shifts }) => {
    const column = document.createElement("section");
    column.className = "schedule-day";
    column.setAttribute("aria-label", `${day}, dag- och kvällspass`);
    const heading = document.createElement("h3");
    heading.textContent = day;
    column.append(heading);
    shifts.forEach((shift) => {
      const isEvening = shift === "Kvällspass";
      const card = document.createElement("div");
      card.className = `shift-card${isEvening ? " evening" : ""}`;
      const title = document.createElement("strong");
      title.textContent = shift;
      const hours = document.createElement("small");
      hours.textContent = isEvening ? "17:30–23:30" : "10:00–17:30";
      const people = document.createElement("div");
      people.className = "shift-people";
      for (let person = 0; person < 2; person += 1) {
        const row = document.createElement("div");
        row.className = "shift-person";
        const label = document.createElement("button");
        label.type = "button";
        label.textContent = "+ Välj person";
        label.addEventListener("click", () => openDialog(
          "Välj personal",
          "Namn",
          "",
          (name) => { label.textContent = name; }
        ));
        const remove = document.createElement("button");
        remove.type = "button";
        remove.textContent = "−";
        remove.setAttribute("aria-label", `Ta bort person från ${day} ${shift}`);
        remove.addEventListener("click", () => row.remove());
        row.append(label, remove);
        people.append(row);
      }
      card.append(title, hours, people);
      column.append(card);
    });
    return column;
  }));

  document.getElementById("add-ingredient").addEventListener("click", () => {
    openDialog("Lägg till ingrediens", "Ingrediens", "", (name) => {
      stock.push({ name, value: "0" });
      renderInventory("stock-list", stock);
    });
  });
  document.getElementById("add-shopping-item").addEventListener("click", () => {
    openDialog("Lägg till vara", "Vara", "", (name) => {
      shopping.push({ name, value: "1" });
      renderInventory("shopping-list", shopping);
    });
  });
  document.getElementById("finish-shopping").addEventListener("click", () => {
    showStatus("inventory-status", "Inköpslistan är markerad som klar.");
  });
  document.getElementById("reset-usage").addEventListener("click", () => {
    usage.forEach((item) => { item.value = "0"; });
    renderUsage();
    showStatus("inventory-status", "Veckans förbrukning har nollställts.");
  });

  document.getElementById("add-performance").addEventListener("click", () => {
    openDialog("Boka uppträdande", "Bandets namn", "", (name) => {
      performances.push({ date: "Nytt datum", day: "Tid meddelas", name });
      renderPerformances();
    });
  });

  dialogForm.addEventListener("submit", (event) => {
    event.preventDefault();
    const value = dialogInput.value.trim();
    if (value && dialogAction) {
      dialogAction(value);
    }
    dialog.close();
  });
  document.getElementById("dialog-cancel").addEventListener("click", () => dialog.close());

  renderSavedDishes();
  renderCategories();
  renderLunchDishes();
  renderInventory("stock-list", stock);
  renderInventory("shopping-list", shopping);
  renderUsage();
  renderPerformances();
  renderReviews();
})();
