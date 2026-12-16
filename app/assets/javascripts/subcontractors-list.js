document.addEventListener("DOMContentLoaded", function () {

    var table = document.getElementById("subcontractors-table");

    if (!table) {
        return;
    }

    var sortUrl = table.getAttribute("data-sort-url");

    if (!sortUrl) {
        return;
    }

    if (typeof MOJFrontend !== "undefined") {
        MOJFrontend.initAll();
    }

    function assignSortButtonIds() {

        var headers = table.querySelectorAll("th[data-sort-column]");

        for (var i = 0; i < headers.length; i++) {

            var column = headers[i].getAttribute("data-sort-column");
            var button = headers[i].querySelector("button");

            if (button && column) {
                button.id = "sort-" + column;
            }
        }
    }

    function restoreSortFocus() {

        var hash = window.location.hash;

        if (hash.indexOf("#sort-") !== 0) {
            return;
        }

        var button = document.getElementById(hash.slice(1));

        if (!button || !table.contains(button)) {
            return;
        }

        window.setTimeout(function () {
            button.focus();
        }, 100);
    }

    function getNextSortOrder(currentSortOrder) {
        if (currentSortOrder === "ascending") {
            return "descending";
        }

        return "ascending";
    }

    function redirectToServerSort(column, nextSortOrder) {

        var params = new URLSearchParams(window.location.search);

        params.set("sortBy", column);
        params.set("sortOrder", nextSortOrder);
        params.delete("page");

        var url = new URL(sortUrl, window.location.origin);

        url.search = params.toString();
        url.hash = "sort-" + column;

        window.location.href = url.toString();
    }

    assignSortButtonIds();
    restoreSortFocus();

    table.addEventListener("click", function (event) {

        var button = event.target.closest("th[data-sort-column] button");

        if (!button || !table.contains(button)) {
            return;
        }

        event.preventDefault();
        event.stopImmediatePropagation();

        var sortableHeader = button.closest("th");

        var column = sortableHeader.getAttribute("data-sort-column");

        var currentSortOrder = sortableHeader.getAttribute("aria-sort") || "none";

        var nextSortOrder = getNextSortOrder(currentSortOrder);

        redirectToServerSort(column, nextSortOrder);

    }, true);

});
