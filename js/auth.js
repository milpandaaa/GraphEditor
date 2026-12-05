(function () {
    var logoutButton = document.getElementById("logout-btn");
    if (logoutButton) {
        logoutButton.addEventListener("click", function () {
            var match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
            var token = match ? decodeURIComponent(match[1]) : "";
            fetch("/logout", {
                method: "POST",
                headers: {"X-XSRF-TOKEN": token},
                redirect: "manual"
            }).then(function (response) {
                if (response.type === "opaqueredirect" || (response.status >= 200 && response.status < 400)) {
                    window.location.assign("/login?logout");
                    return;
                }
                window.alert("Не удалось выйти. Обновите страницу и попробуйте снова.");
            });
        });
    }

    var adminLink = document.getElementById("admin-link");
    if (!adminLink) {
        return;
    }
    fetch("/api/me", {headers: {"Accept": "application/json"}})
        .then(function (response) {
            return response.ok ? response.json() : null;
        })
        .then(function (me) {
            if (me && me.role === "ADMIN") {
                adminLink.hidden = false;
            }
        });
})();
