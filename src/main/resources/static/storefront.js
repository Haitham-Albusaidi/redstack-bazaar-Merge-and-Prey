const byId = (id) => document.getElementById(id);
const basket = new Map();
const filters = byId('filters');
const categoryNav = filters.querySelector('.category-nav');
const signIn = byId('sign-in');
const signInForm = byId('sign-in-form');
const signUp = byId('sign-up');
const signUpForm = byId('sign-up-form');
const signUpButton = byId('signup-button');
const closeSignUp = byId('close-sign-up');
const accountButton = byId('account-button');
const checkoutButton = byId('checkout');
const downloadButton = byId('download-invoice');
const adminReportForm = byId('admin-report-form');
const adminRoleForm = byId('admin-role-form');
const adminVendorForm = byId('admin-vendor-form');
const adminOrderForm = byId('admin-order-form');
const profile = byId('profile');
const confirmDelete = byId('confirm-delete');
const staffScanForm = byId('staff-scan-form');
const staffOrderForm = byId('staff-order-form');
const staffScanList = byId('staff-scan-list');
const staffProductFilter = byId('staff-product-filter');
const staffProducts = staffScanForm.elements.productId;
const staffOrders = byId('staff-order-list');
const staffDecodeButton = byId('staff-decode');
const staffPanel = byId('staff-panel');
const vendorPanel = byId('vendor-panel');
const inventoryWorkspace = byId('inventory-workspace');
const confirmOrderCancel = byId('confirm-order-cancel');
const confirmScanClear = byId('confirm-scan-clear');
const adminScanEdit = byId('admin-scan-edit');
const vendorForm = byId('vendor-product-form');
const vendorProducts = byId('vendor-product-list');
const vendorOrders = byId('vendor-order-list');
const vendorDeleteDialog = byId('confirm-product-delete');
const omr = new Intl.NumberFormat('en-OM', { minimumFractionDigits: 3, maximumFractionDigits: 3 });
const recordDate = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short', hour12: false });
const categories = { CLOTHES: 'Clothes', ELECTRONICS: 'Electronics', FURNITURE: 'Furniture', TOYS: 'Toys' };
const reports = {
    'top-products': { name: 'Product', value: 'Units sold', rows: (row) => [row.name, row.unitsSold, row.productId] },
    'revenue-by-vendor': { name: 'Vendor shop', value: 'Revenue', rows: (row) => [row.shopName, money(row.revenue), row.vendorId] },
    'revenue-by-category': { name: 'Category', value: 'Revenue', rows: (row) => [categories[row.category], money(row.revenue)] },
    'low-stock': { name: 'Product', value: 'In stock', rows: (row) => [row.name, row.stock, row.productId] }
};
const orderTransitions = {
    PLACED: ['PAID', 'CANCELLED'],
    PAID: ['SHIPPED', 'CANCELLED'],
    SHIPPED: ['DELIVERED']
};
const staffActions = { PAID: 'Mark as paid', SHIPPED: 'Mark as shipped', DELIVERED: 'Mark as delivered', CANCELLED: 'Cancel order' };
const directories = {
    users: {
        path: '/api/admin/users', form: adminRoleForm, filter: byId('admin-user-filter'),
        status: byId('admin-user-list-status'),
        label: (user) => user.fullName + ' · ' + user.email + ' · ' + user.role
    },
    vendors: {
        path: '/api/admin/vendors', form: adminVendorForm, filter: byId('admin-vendor-filter'),
        status: byId('admin-vendor-list-status'),
        label: (shop) => shop.shopName + ' · ' + shop.email + ' · ' + shop.status
    },
    orders: {
        path: '/api/orders', form: adminOrderForm, filter: byId('admin-order-filter'),
        status: byId('admin-order-list-status'), label: orderLabel, searchText: orderSearchText
    }
};

let account = null;
let authorization = null;
let receipt = null;
let receiptOwnerId = null;
let placingOrder = false;
let downloadingInvoice = false;
let page = 0;
let catalogAttemptPage = 0;
let catalogRequest;
let catalogSearchTimer;
let adminReportRequest;
let adminReportData;
let pendingDeletion;
let deletingAccount = false;
let profileRequest;
let profileOrders = [];
let staffHistoryRequest;
let staffDetailsRequest;
let staffProductRequest;
let staffProductSearchTimer;
let staffProductPage = 0;
let staffOrderRequest;
let staffOrderUpdating = false;
let pendingOrderCancellation;
let staffScanBusy = false;
let scanPreview;
let adminScanBusy = false;
let staffOrderRecords = [];
let staffScanRecords = [];
let vendorCatalog = [];
let vendorOrderRecords = [];
let vendorCatalogRequest;
let vendorOrderRequest;
let writingProduct = false;
let productToDelete;

function canShop() {
    return !account || account.role === 'CUSTOMER';
}

function canUseInventory() {
    return ['STAFF', 'ADMIN'].includes(account?.role);
}

function statusLabel(status) {
    return status ? status[0] + status.slice(1).toLowerCase() : '';
}

function element(tag, text, className) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (className) node.className = className;
    return node;
}

function icon(name) {
    const namespace = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(namespace, 'svg');
    const use = document.createElementNS(namespace, 'use');
    svg.setAttribute('class', 'icon');
    svg.setAttribute('aria-hidden', 'true');
    use.setAttribute('href', '#icon-' + name);
    svg.append(use);
    return svg;
}

function button(label, action, accessibleName) {
    const control = element('button', label);
    control.type = 'button';
    if (accessibleName) control.setAttribute('aria-label', accessibleName);
    control.addEventListener('click', action);
    return control;
}

function message(id, text) {
    const node = byId(id);
    node.textContent = text;
    if (id !== 'checkout-error') node.hidden = !text;
}

function money(amount) {
    return omr.format(amount) + ' OMR';
}

async function api(path, { method = 'GET', auth, body, signal } = {}) {
    const headers = new Headers();
    if (auth) headers.set('Authorization', auth);
    if (body) headers.set('Content-Type', 'application/json');
    const response = await fetch(path, {
        method, headers, signal, credentials: 'omit', redirect: 'error',
        body: body ? JSON.stringify(body) : undefined
    });
    if (response.ok) return response;

    const details = await response.json().catch(() => null);
    const error = new Error(details?.message || 'The Bazaar API could not complete the request.');
    error.status = response.status;
    error.fieldErrors = details?.fieldErrors;
    throw error;
}

function updateAccount() {
    accountButton.textContent = account ? 'Sign out' : 'Sign in';
    accountButton.title = account ? 'Signed in as ' + account.fullName : '';
    accountButton.disabled = placingOrder || downloadingInvoice;
    signUpButton.hidden = Boolean(account);
    byId('profile-button').hidden = account?.role !== 'CUSTOMER';
    const isAdmin = account?.role === 'ADMIN';
    byId('admin-link').hidden = byId('admin-panel').hidden = !isAdmin;
    byId('admin-account').textContent = isAdmin ? account.fullName : '';
    const isStaff = account?.role === 'STAFF';
    byId('staff-link').hidden = byId('staff-panel').hidden = !isStaff;
    byId('staff-account').textContent = isStaff ? account.fullName : '';
    const isVendor = account?.role === 'VENDOR';
    byId('vendor-link').hidden = byId('vendor-panel').hidden = !isVendor;
    byId('vendor-account').textContent = isVendor ? account.fullName : '';
    byId('storefront-intro').hidden = isAdmin || isStaff || isVendor;
    byId('cart-link').hidden = byId('cart').hidden = !canShop();
    byId('shop').classList.toggle('browse-only', !canShop());
}

function clearAccount() {
    if (account?.role === 'VENDOR') {
        vendorCatalog = [];
        vendorOrderRecords = [];
        byId('vendor-product-filter').value = '';
        byId('vendor-order-filter').value = '';
        vendorProducts.replaceChildren(option('', 'New product'));
        vendorOrders.replaceChildren();
        vendorOrders.disabled = true;
        byId('vendor-order-details').hidden = true;
        byId('vendor-order-items').replaceChildren();
        byId('vendor-order-summary').textContent = '';
        selectVendorProduct();
        for (const id of ['vendor-product-list-status', 'vendor-product-status', 'vendor-order-status']) byId(id).textContent = '';
    }
    if (canUseInventory()) {
        staffHistoryRequest?.abort();
        staffDetailsRequest?.abort();
        staffProductRequest?.abort();
        staffOrderRequest?.abort();
        clearTimeout(staffProductSearchTimer);
        staffScanForm.reset();
        staffOrderForm.reset();
        staffProductFilter.value = '';
        byId('staff-order-filter').value = '';
        byId('staff-scan-filter').value = '';
        staffOrderRecords = [];
        staffScanRecords = [];
        staffProducts.replaceChildren();
        staffOrders.replaceChildren();
        staffScanList.replaceChildren();
        staffProducts.disabled = true;
        scanPreview = null;
        byId('staff-scan-preview').hidden = true;
        byId('staff-order-actions').replaceChildren();
        byId('staff-order-actions').hidden = true;
        byId('admin-scan-edit').hidden = true;
        byId('admin-scan-status').textContent = '';
        byId('staff-product-pagination').hidden = true;
        byId('staff-scan-details').replaceChildren();
        byId('staff-scan-details').hidden = true;
        for (const id of ['staff-scan-status', 'staff-order-status', 'staff-history-status', 'staff-product-list-status', 'staff-order-list-status']) byId(id).textContent = '';
    }
    if (account?.role === 'ADMIN') {
        adminReportRequest?.abort();
        adminReportData = null;
        byId('admin-report-filter').value = '';
        byId('admin-report-rows').replaceChildren();
        byId('admin-report-table').hidden = true;
        byId('admin-report-status').textContent = '';
        byId('admin-role-status').textContent = '';
        byId('admin-vendor-status').textContent = '';
        adminRoleForm.reset();
        adminVendorForm.reset();
        for (const [panel, directory] of Object.entries(directories)) {
            directory.entries = [];
            if (directory.filter) directory.filter.value = '';
            renderDirectory(panel);
            directory.status.textContent = '';
        }
        byId('admin-order-status').textContent = '';
    }
    authorization = null;
    account = null;
    receipt = null;
    receiptOwnerId = null;
    byId('confirmation').hidden = true;
    message('checkout-error', '');
    message('basket-notice', '');
    updateAccount();
    renderBasket();
}

function openSignIn(notice = '') {
    message('sign-in-error', '');
    message('sign-in-notice', notice);
    signIn.showModal();
}

accountButton.addEventListener('click', () => {
    if (!account) return openSignIn();
    clearAccount();
    byId('announcement').textContent = 'Signed out. Your basket is still available.';
});

byId('close-sign-in').addEventListener('click', () => signIn.close());

function updateShopField() {
    const { role, shopName } = signUpForm.elements;
    const isVendor = role.value === 'VENDOR';
    byId('signup-shop').hidden = !isVendor;
    shopName.disabled = !isVendor;
    shopName.required = isVendor;
}

signUpButton.addEventListener('click', () => {
    signUpForm.reset();
    signUpForm.hidden = false;
    closeSignUp.textContent = 'Cancel';
    message('signup-error', '');
    message('signup-notice', '');
    updateShopField();
    signUp.showModal();
});
closeSignUp.addEventListener('click', () => signUp.close());
signUp.addEventListener('cancel', (event) => {
    if (closeSignUp.disabled) event.preventDefault();
});
signUp.addEventListener('close', () => {
    signUpForm.elements.password.value = '';
});
signUpForm.elements.role.addEventListener('change', updateShopField);

signUpForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submit = signUpForm.querySelector('[type="submit"]');
    if (submit.disabled) return;
    const { fullName, email, password, role, shopName } = signUpForm.elements;
    const body = {
        fullName: fullName.value.trim(),
        email: email.value.trim(),
        password: password.value,
        role: role.value
    };
    if (body.role === 'VENDOR') body.shopName = shopName.value.trim();
    if (!body.fullName || (body.role === 'VENDOR' && !body.shopName)) {
        message('signup-error', 'Enter your full name' + (body.role === 'VENDOR' ? ' and shop name.' : '.'));
        (!body.fullName ? fullName : shopName).focus();
        return;
    }
    message('signup-error', '');
    submit.disabled = closeSignUp.disabled = true;
    submit.textContent = 'Creating account…';
    try {
        await api('/api/auth/signup', { method: 'POST', body, signal: AbortSignal.timeout(15000) });
        password.value = '';
        if (body.role === 'CUSTOMER') {
            signUp.close();
            signInForm.elements.email.value = body.email;
            openSignIn('Account created. Sign in to start shopping.');
            signInForm.elements.password.focus();
        } else {
            signUpForm.hidden = true;
            closeSignUp.textContent = 'Close';
            message('signup-notice', 'Vendor account created. Your shop is pending approval.');
            byId('signup-notice').focus();
        }
    } catch (error) {
        const fields = Object.values(error.fieldErrors || {}).filter((value) => typeof value === 'string');
        const feedback = error.status === 409 ? 'This email already has an account. Use Sign in or enter a different email.'
            : error.status === 400 ? fields.join(' ') || error.message
                : 'Signup could not be confirmed. Try signing in or check your connection before retrying.';
        message('signup-error', feedback);
    } finally {
        submit.disabled = closeSignUp.disabled = false;
        submit.textContent = 'Create account';
    }
});

signInForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const submit = signInForm.querySelector('[type="submit"]');
    if (submit.disabled) return;
    submit.disabled = true;
    submit.textContent = 'Signing in…';
    message('sign-in-error', '');
    const { email, password } = signInForm.elements;
    const bytes = new TextEncoder().encode(email.value.trim() + ':' + password.value);
    const auth = 'Basic ' + btoa(Array.from(bytes, (byte) => String.fromCharCode(byte)).join(''));
    password.value = '';
    try {
        const response = await api('/api/me', { auth });
        const user = await response.json();
        if (!signIn.open) return;
        authorization = auth;
        account = user;
        if (receiptOwnerId !== user.id) {
            receipt = null;
            receiptOwnerId = null;
        }
        byId('confirmation').hidden = !receipt;
        updateAccount();
        renderBasket();
        message('checkout-error', '');
        message('basket-notice', '');
        signIn.close();
        byId('announcement').textContent = 'Signed in as ' + user.fullName + '.';
        if (user.role === 'ADMIN') {
            byId('admin-title').focus();
            openAdminPanel('reports');
        } else if (user.role === 'STAFF') {
            byId('staff-title').focus();
            openStaffView('orders');
        } else if (user.role === 'VENDOR') {
            showVendorApproval();
            byId('vendor-tools-title').focus();
            openVendorView('products');
        }
    } catch (error) {
        message('sign-in-error', error.status === 401
            ? 'Check your email and password, then try again.'
            : 'Sign-in is unavailable. Check your connection and try again.');
    } finally {
        submit.disabled = false;
        submit.textContent = 'Sign in';
    }
});

function changeQuantity(product, quantity) {
    if (placingOrder || !canShop()) return;
    if (quantity > 0) basket.set(product.id, { product, quantity });
    else basket.delete(product.id);
    message('checkout-error', '');
    renderBasket();
    byId('announcement').textContent = product.name + (quantity ? ': ' + quantity + ' in basket.' : ' removed.');
}

function renderBasket() {
    let count = 0;
    let subtotal = 0;
    let blocked = false;
    const cartItems = byId('cart-items');
    const focusedControl = document.activeElement;
    const hadLineFocus = cartItems.contains(focusedControl);
    const focusIndex = hadLineFocus ? Array.from(cartItems.children).indexOf(focusedControl.closest('.cart-line')) : -1;
    const focusKey = focusedControl.dataset.lineAction;
    const rows = [];
    for (const { product, quantity } of basket.values()) {
        count += quantity;
        const lineTotal = Math.round(Number(product.price) * 1000) * quantity;
        subtotal += lineTotal;
        const row = element('li', null, 'cart-line');
        const lineHeading = element('div', null, 'line-heading');
        lineHeading.append(element('strong', product.name, 'line-title'), element('span', money(lineTotal / 1000), 'line-price'));
        row.append(lineHeading);
        const controls = element('div', null, 'line-controls');
        row.dataset.productId = product.id;
        const decrease = button('−', () => changeQuantity(product, quantity - 1), 'Decrease ' + product.name + ' quantity');
        const increase = button('+', () => changeQuantity(product, quantity + 1), 'Increase ' + product.name + ' quantity');
        const remove = button('Remove', () => changeQuantity(product, 0), 'Remove ' + product.name);
        decrease.dataset.lineAction = 'decrease';
        increase.dataset.lineAction = 'increase';
        remove.dataset.lineAction = 'remove';
        remove.className = 'remove';
        decrease.disabled = remove.disabled = placingOrder;
        increase.disabled = placingOrder || quantity >= product.stock;
        controls.append(decrease, element('span', quantity, 'line-quantity'), increase, remove);
        row.append(controls);
        if (quantity > product.stock) {
            blocked = true;
            row.append(element('p', product.stock === 0 ? 'No longer available. Remove this item to continue.'
                : `Only ${product.stock} available. Reduce the quantity to continue.`, 'error'));
        }
        rows.push(row);
    }
    cartItems.replaceChildren(...rows);
    byId('cart-empty').hidden = count > 0;
    const itemCount = count + (count === 1 ? ' item' : ' items');
    const cartLink = byId('cart-link');
    byId('basket-count').textContent = count;
    cartLink.dataset.filled = String(count > 0);
    cartLink.setAttribute('aria-label', 'Basket, ' + itemCount);
    byId('cart-count').textContent = itemCount;
    byId('cart-total').textContent = money(subtotal / 1000);
    byId('basket-summary').hidden = count === 0;
    byId('mobile-basket').hidden = !canShop() || count === 0;
    byId('mobile-basket-count').textContent = '· ' + itemCount;
    byId('mobile-basket-total').textContent = money(subtotal / 1000);
    checkoutButton.textContent = placingOrder ? 'Placing order…' : account ? 'Place order' : 'Sign in to order';
    checkoutButton.disabled = !canShop() || count === 0;
    checkoutButton.setAttribute('aria-disabled', String(placingOrder || blocked));
    byId('checkout-blocked').hidden = !blocked;
    if (blocked) checkoutButton.setAttribute('aria-describedby', 'checkout-blocked');
    else checkoutButton.removeAttribute('aria-describedby');
    if (hadLineFocus) {
        const productId = focusedControl.closest('.cart-line')?.dataset.productId;
        const row = rows.find((item) => item.dataset.productId === productId) ?? rows[Math.min(focusIndex, rows.length - 1)];
        const enabled = Array.from(row?.querySelectorAll('button:not(:disabled)') ?? []);
        (enabled.find((control) => control.dataset.lineAction === focusKey) || enabled[0] || byId('cart')).focus();
    }
    for (const add of byId('products').querySelectorAll('.product-add')) {
        const product = add.product;
        const isStaff = account?.role === 'STAFF';
        const quantity = basket.get(product.id)?.quantity ?? 0;
        const isAtLimit = quantity >= product.stock;
        add.hidden = !isStaff && !canShop();
        const label = isStaff ? 'Scan stock' : product.stock <= 0 ? 'Out of stock' : isAtLimit ? 'Limit reached' : 'Add to basket';
        add.lastElementChild.textContent = label;
        add.firstElementChild.hidden = isStaff || isAtLimit;
        add.setAttribute('aria-label', label === 'Add to basket' ? 'Add to basket: ' + product.name : label + ': ' + product.name);
        add.disabled = !isStaff && (placingOrder || isAtLimit);
        const feedback = add.closest('.product-row').querySelector('.product-quantity');
        feedback.hidden = !canShop() || quantity === 0;
        feedback.textContent = quantity + ' in basket';
    }
}

function productRow(product) {
    const row = element('li', null, 'product-row');
    row.tabIndex = -1;
    const categoryArt = element('div', null, 'product-art');
    categoryArt.dataset.category = product.category;
    categoryArt.append(icon(categories[product.category] ? product.category.toLowerCase() : 'all'));
    const description = element('div', null, 'product-copy');
    const stock = product.stock > 0 ? product.stock + ' in stock' : 'Out of stock';
    const metadata = element('p', null, 'product-meta');
    const availability = element('span', stock, 'stock-label');
    availability.dataset.available = String(product.stock > 0);
    const feedback = element('span', null, 'product-quantity');
    feedback.hidden = true;
    metadata.append(element('span', categories[product.category]), availability, feedback);
    description.append(element('h3', product.name));
    if (product.description) description.append(element('p', product.description, 'product-description'));
    description.append(metadata);
    const buy = element('div', null, 'product-buy');
    const add = button('Add to basket', () => {
        if (account?.role === 'STAFF') {
            staffProductFilter.value = product.name;
            openStaffView('scans', product);
            staffScanForm.elements.sequence.focus();
            return;
        }
        changeQuantity(product, (basket.get(product.id)?.quantity ?? 0) + 1);
        if (add.disabled) row.focus({ preventScroll: true });
        const shortcut = byId('mobile-basket').getBoundingClientRect();
        const control = add.getBoundingClientRect();
        if (shortcut.height && control.bottom > shortcut.top && control.top < shortcut.bottom) {
            add.scrollIntoView({ block: 'nearest' });
        }
    });
    add.className = 'product-add';
    add.replaceChildren(icon('plus'), element('span', 'Add to basket'));
    add.product = product;
    buy.append(element('strong', money(product.price), 'price'), add);
    row.append(categoryArt, description, buy);
    return row;
}

async function loadCatalog(requestedPage = 0, focusResults = false) {
    clearTimeout(catalogSearchTimer);
    catalogRequest?.abort();
    const request = new AbortController();
    catalogRequest = request;
    catalogAttemptPage = requestedPage;
    const params = new URLSearchParams();
    for (const [name, value] of new FormData(filters)) {
        if (value.trim()) params.set(name, value.trim());
    }
    params.set('page', requestedPage);
    params.set('size', 8);
    byId('catalog-retry').hidden = true;
    byId('clear-filters').hidden = true;
    byId('previous-page').disabled = byId('next-page').disabled = true;
    byId('catalog-status').textContent = 'Loading products…';
    byId('products').setAttribute('aria-busy', 'true');
    byId('results-count').textContent = '';
    try {
        const response = await api('/api/products?' + params, { signal: request.signal });
        const result = await response.json();
        if (request.signal.aborted) return;
        if (result.totalPages > 0 && requestedPage >= result.totalPages) {
            return loadCatalog(result.totalPages - 1, focusResults);
        }
        page = result.page;
        for (const product of result.content) {
            const line = basket.get(product.id);
            if (line) line.product = product;
        }
        byId('products').replaceChildren(...result.content.map(productRow));
        byId('results-count').textContent = result.totalElements + (result.totalElements === 1 ? ' product' : ' products');
        const narrowed = params.has('q') || params.has('category');
        byId('catalog-status').textContent = result.content.length ? '' : narrowed
            ? 'No products match your search or category.' : 'No products are listed yet.';
        byId('clear-filters').hidden = result.content.length > 0 || !narrowed;
        byId('pagination').hidden = result.totalPages < 2;
        byId('previous-page').disabled = page <= 0;
        byId('next-page').disabled = page >= result.totalPages - 1;
        byId('page-indicator').textContent = 'Page ' + (page + 1) + ' of ' + result.totalPages;
        renderBasket();
        if (focusResults) byId('catalog').focus();
    } catch (error) {
        if (request.signal.aborted) return;
        byId('products').replaceChildren();
        byId('pagination').hidden = true;
        byId('catalog-status').textContent = 'Products could not be loaded. Check your connection and retry.';
        byId('catalog-retry').hidden = false;
        if (focusResults) byId('catalog-retry').focus();
    } finally {
        if (!request.signal.aborted) byId('products').setAttribute('aria-busy', 'false');
    }
}

filters.addEventListener('submit', (event) => {
    event.preventDefault();
    loadCatalog();
});
filters.addEventListener('change', (event) => {
    if (event.target.matches('select')) loadCatalog();
});
function selectCategory(category) {
    filters.elements.category.value = category;
    for (const control of categoryNav.querySelectorAll('button')) {
        control.setAttribute('aria-pressed', String(control.dataset.category === category));
    }
}
categoryNav.addEventListener('click', (event) => {
    const control = event.target.closest('button[data-category]');
    if (!control || control.dataset.category === filters.elements.category.value) return;
    selectCategory(control.dataset.category);
    loadCatalog();
});
byId('clear-filters').addEventListener('click', () => {
    filters.elements.q.value = '';
    selectCategory('');
    filters.elements.q.focus();
    loadCatalog();
});
filters.elements.q.addEventListener('input', () => {
    clearTimeout(catalogSearchTimer);
    catalogRequest?.abort();
    catalogSearchTimer = setTimeout(loadCatalog, 220);
});
byId('catalog-retry').addEventListener('click', () => loadCatalog(catalogAttemptPage, true));
byId('previous-page').addEventListener('click', () => loadCatalog(page - 1, true));
byId('next-page').addEventListener('click', () => loadCatalog(page + 1, true));

async function refreshBasketProducts() {
    await Promise.all([...basket].map(async ([id, line]) => {
        try {
            const response = await api('/api/products/' + encodeURIComponent(id), { signal: AbortSignal.timeout(8000) });
            line.product = await response.json();
        } catch (error) {
            if (error.status === 404) line.product = { ...line.product, stock: 0 };
        }
    }));
    return [...basket.values()].some(({ product, quantity }) => quantity > product.stock);
}

checkoutButton.addEventListener('click', async () => {
    if (checkoutButton.getAttribute('aria-disabled') === 'true' || !canShop() || !basket.size) return;
    if (!account) return openSignIn('Sign in to return to your basket and place your order.');
    message('checkout-error', '');
    message('basket-notice', '');
    const items = [...basket].map(([productId, { quantity }]) => ({ productId, quantity }));
    placingOrder = true;
    updateAccount();
    renderBasket();
    try {
        const response = await api('/api/orders', { method: 'POST', auth: authorization, body: { items }, signal: AbortSignal.timeout(15000) });
        const result = await response.json();
        receipt = result.invoice;
        receiptOwnerId = account.id;
        basket.clear();
        byId('order-id').textContent = result.order.id;
        byId('order-receipt-status').textContent = statusLabel(result.order.status);
        byId('order-total').textContent = money(result.order.total);
        byId('invoice-number').textContent = receipt.invoiceNumber;
        message('invoice-error', '');
        byId('confirmation').hidden = false;
        byId('receipt-title').focus();
        loadCatalog(page);
    } catch (error) {
        if (error.status === 401) {
            clearAccount();
            message('checkout-error', 'Sign in again to place your order. Your basket was kept.');
        } else if (error.status === 409 || error.status === 404) {
            const blocked = await refreshBasketProducts();
            message('checkout-error', blocked ? 'Availability changed since you added these items.'
                : 'Couldn’t confirm availability. Review your basket and try again.');
            loadCatalog(page);
        } else if (error.status === 400) {
            message('checkout-error', 'This order couldn’t be placed. Check the items and quantities in your basket.');
        } else {
            message('checkout-error', 'We couldn’t confirm your order. Check your order history in Profile before trying again.');
        }
    } finally {
        placingOrder = false;
        updateAccount();
        renderBasket();
    }
});

downloadButton.addEventListener('click', async () => {
    if (!receipt || !authorization || downloadingInvoice) return;
    downloadingInvoice = true;
    downloadButton.disabled = true;
    updateAccount();
    message('invoice-error', '');
    const { id, invoiceNumber } = receipt;
    try {
        const response = await api('/api/invoices/' + encodeURIComponent(id) + '/download', { auth: authorization });
        const url = URL.createObjectURL(await response.blob());
        const link = element('a');
        link.href = url;
        link.download = invoiceNumber + '.txt';
        document.body.append(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
        const text = error.status === 404 ? 'The invoice file is unavailable. Try the download again shortly.'
            : error.status === 401 ? 'The session expired. Sign in again, then retry the download.'
                : 'The invoice could not be downloaded. Please try again.';
        message('invoice-error', text);
        if (error.status === 401) {
            authorization = null;
            account = null;
            byId('confirmation').hidden = true;
            message('basket-notice', text);
            updateAccount();
            renderBasket();
        }
    } finally {
        downloadingInvoice = false;
        downloadButton.disabled = false;
        updateAccount();
        if (!account) accountButton.focus();
    }
});

function adminError(error, status, deniedMessage = 'Admin access is required. Sign in with an admin account.') {
    if (error.status === 401) {
        clearAccount();
        openSignIn('Your session expired. Sign in again to continue.');
    } else {
        status.textContent = error.status === 403 ? deniedMessage
            : error.status ? error.message : 'The request could not be confirmed. Check your connection and try again.';
    }
}

async function loadAdminReport() {
    if (account?.role !== 'ADMIN') return;
    adminReportRequest?.abort();
    const request = new AbortController();
    adminReportRequest = request;
    const selection = adminReportForm.elements.report.value;
    const report = reports[selection];
    const status = byId('admin-report-status');
    const table = byId('admin-report-table');
    adminReportData = null;
    table.hidden = true;
    byId('admin-report-scope').textContent = selection === 'low-stock'
        ? 'Shows products with fewer than five units in stock.'
        : 'Counts paid, shipped, and delivered orders. To record a payment, update the order under Orders.';
    status.textContent = 'Loading report…';
    try {
        const response = await api('/api/admin/reports/' + selection, { auth: authorization, signal: request.signal });
        const data = await response.json();
        if (request.signal.aborted) return;
        adminReportData = { report, selection, entries: data.map(report.rows) };
        renderAdminReport();
    } catch (error) {
        if (!request.signal.aborted) adminError(error, status);
    }
}

function renderAdminReport() {
    if (!adminReportData) return;
    const { report, selection, entries } = adminReportData;
    const query = byId('admin-report-filter').value;
    const rows = entries.filter((entry) => matchesSearch(entry.join(' '), query)).map(([name, value, id]) => {
        const row = element('tr');
        const cell = element('td', name);
        if (id) cell.append(element('span', id, 'report-id'));
        row.append(cell, element('td', value));
        return row;
    });
    byId('admin-report-name').textContent = report.name;
    byId('admin-report-value').textContent = report.value;
    byId('admin-report-rows').replaceChildren(...rows);
    byId('admin-report-table').hidden = !rows.length;
    const empty = selection === 'low-stock' ? 'No products are below the stock threshold.' : 'No qualifying sales yet.';
    byId('admin-report-status').textContent = resultCount(rows.length, entries.length ? 'No matching rows.' : empty);
}

byId('admin-report-filter').addEventListener('input', renderAdminReport);
adminReportForm.addEventListener('submit', (event) => {
    event.preventDefault();
    loadAdminReport();
});
adminReportForm.elements.report.addEventListener('change', loadAdminReport);

function openAdminPanel(panel) {
    if (account?.role !== 'ADMIN') return;
    for (const control of byId('admin-navigation').querySelectorAll('button')) {
        const selected = control.dataset.panel === panel;
        control.setAttribute('aria-pressed', String(selected));
        byId('admin-' + control.dataset.panel).hidden = !selected;
    }
    if (panel === 'reports') loadAdminReport();
    else if (panel === 'scans') openInventoryWorkspace(byId('admin-scans'));
    else loadDirectory(panel);
}

byId('admin-navigation').addEventListener('click', (event) => {
    const control = event.target.closest('button[data-panel]');
    if (control) openAdminPanel(control.dataset.panel);
});

function option(value, label) {
    const entry = element('option', label);
    entry.value = value;
    return entry;
}

function matchesSearch(text, search) {
    const value = text.toLowerCase();
    return search.trim().toLowerCase().split(/\s+/).every((word) => value.includes(word));
}

function fillRecordList(select, entries, label, { query = '', searchText = label, selectedId = select.value, newLabel } = {}) {
    const matches = entries.filter((entry) => matchesSearch(searchText(entry) + ' ' + entry.id, query));
    const options = matches.map((entry) => option(entry.id, label(entry)));
    if (newLabel) options.unshift(option('', newLabel));
    select.replaceChildren(...options);
    select.value = matches.some((entry) => entry.id === selectedId) ? selectedId : '';
    select.disabled = !newLabel && matches.length === 0;
    return matches.length;
}

function resultCount(count, emptyMessage = 'No matching results.') {
    return count ? count + (count === 1 ? ' result' : ' results') : emptyMessage;
}

function orderLabel(order) {
    return [statusLabel(order.status), order.placedAt?.replace('T', ' ').slice(0, 16), '#' + order.id.slice(-8)]
        .filter(Boolean).join(' · ');
}

function orderSearchText(order) {
    return [orderLabel(order), ...(order.items || []).map((item) => item.productName)].join(' ');
}

function currentRecord(panel) {
    const directory = directories[panel];
    return (directory.entries || []).find((entry) => entry.id === directory.form.elements.id.value);
}

function showSelection(panel) {
    const record = currentRecord(panel);
    if (panel === 'users') {
        byId('admin-user-meta').textContent = record ? 'User ID: ' + record.id : '';
        adminRoleForm.elements.role.value = record?.role || '';
        byId('admin-delete-user').disabled = deletingAccount || !['CUSTOMER', 'VENDOR'].includes(record?.role);
    } else if (panel === 'vendors') {
        byId('admin-vendor-meta').textContent = record ? 'Shop ID: ' + record.id : '';
        adminVendorForm.elements.status.value = record?.status || '';
        byId('admin-delete-vendor').disabled = deletingAccount || !record;
    } else {
        byId('admin-order-meta').textContent = record ? (record.items || []).map((item) => item.quantity + ' × ' + item.productName).join(' · ') : '';
        const transitions = orderTransitions[record?.status] || [];
        adminOrderForm.elements.status.replaceChildren(option('', 'Choose a status'), ...transitions.map((status) => option(status, status)));
        adminOrderForm.querySelector('[type="submit"]').disabled = !transitions.length;
    }
}

function renderDirectory(panel, preferredId) {
    const data = directories[panel];
    const select = data.form.elements.id;
    const count = fillRecordList(select, data.entries || [], data.label, {
        query: data.filter?.value, selectedId: preferredId, searchText: data.searchText
    });
    data.status.textContent = resultCount(count, 'No matching records.');
    showSelection(panel);
}

async function loadDirectory(panel, selectedId) {
    if (account?.role !== 'ADMIN') return;
    const admin = account;
    const data = directories[panel];
    const request = Symbol(panel);
    data.request = request;
    data.status.textContent = 'Loading…';
    try {
        const response = await api(data.path, { auth: authorization });
        const entries = await response.json();
        if (account !== admin || data.request !== request) return;
        data.entries = entries;
        renderDirectory(panel, selectedId);
    } catch (error) {
        if (account === admin && data.request === request) adminError(error, data.status);
    }
}

for (const [panel, directory] of Object.entries(directories)) {
    directory.filter?.addEventListener('input', () => renderDirectory(panel));
    directory.form.elements.id.addEventListener('change', () => showSelection(panel));
}

function registerAdminUpdate(form, status, field, path, describe, panel) {
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        if (account?.role !== 'ADMIN') return;
        const admin = account;
        const submit = form.querySelector('[type="submit"]');
        if (submit.disabled) return;
        const id = form.elements.id.value.trim();
        if (!currentRecord(panel)) {
            status.textContent = 'Choose a record from the list.';
            form.elements.id.focus();
            return;
        }
        const body = { [field]: form.elements[field].value };
        submit.disabled = true;
        status.textContent = 'Saving…';
        try {
            const response = await api(path(id), { method: 'PATCH', auth: authorization, body });
            const result = await response.json();
            if (account === admin) {
                status.textContent = describe(result);
                loadDirectory(panel, id);
            }
        } catch (error) {
            if (account === admin) adminError(error, status);
        } finally {
            submit.disabled = false;
        }
    });
}

registerAdminUpdate(adminRoleForm, byId('admin-role-status'), 'role',
    (id) => '/api/admin/users/' + id + '/role',
    (result) => result.fullName + ' now has the ' + result.role + ' role.', 'users');
registerAdminUpdate(adminVendorForm, byId('admin-vendor-status'), 'status',
    (id) => '/api/admin/vendors/' + id + '/status',
    (result) => result.shopName + ' is now ' + result.status.toLowerCase() + '.', 'vendors');
registerAdminUpdate(adminOrderForm, byId('admin-order-status'), 'status',
    (id) => '/api/orders/' + id + '/status',
    (result) => 'Order updated to ' + result.status.toLowerCase() + '.', 'orders');

function askToDelete(id, name, panel) {
    if (account?.role !== 'ADMIN' || !id || deletingAccount) return;
    pendingDeletion = { id, name, panel, admin: account };
    confirmDelete.returnValue = 'cancel';
    byId('confirm-delete-description').textContent =
        'Delete ' + name + '? Accounts linked to orders, products, or other records cannot be deleted.';
    confirmDelete.showModal();
}

byId('admin-delete-user').addEventListener('click', () => {
    const user = currentRecord('users');
    if (user) askToDelete(user.id, user.fullName, 'users');
});
byId('admin-delete-vendor').addEventListener('click', () => {
    const shop = currentRecord('vendors');
    if (shop) askToDelete(shop.userId, shop.shopName, 'vendors');
});
confirmDelete.addEventListener('close', async () => {
    const deletion = pendingDeletion;
    pendingDeletion = null;
    if (!deletion || confirmDelete.returnValue !== 'delete' || account !== deletion.admin) return;
    const status = byId(deletion.panel === 'users' ? 'admin-role-status' : 'admin-vendor-status');
    deletingAccount = true;
    showSelection(deletion.panel);
    status.textContent = 'Deleting account…';
    try {
        await api('/api/admin/users/' + encodeURIComponent(deletion.id), { method: 'DELETE', auth: authorization });
        if (account !== deletion.admin) return;
        status.textContent = deletion.name + ' was deleted.';
        await loadDirectory(deletion.panel, '');
    } catch (error) {
        if (account === deletion.admin) {
            adminError(error, status);
        }
    } finally {
        deletingAccount = false;
        if (account === deletion.admin) showSelection(deletion.panel);
    }
});

function renderProfileOrders() {
    const query = byId('profile-order-filter').value;
    const matches = profileOrders.filter((order) => matchesSearch(
        [orderSearchText(order), order.id, displayRecordDate(order.placedAt)].join(' '), query));
    byId('profile-orders').replaceChildren(...matches.map((order) => {
        const item = element('li');
        const heading = element('div', null, 'profile-order-heading');
        const status = element('span', statusLabel(order.status), 'record-choice-badge');
        status.dataset.status = order.status;
        const reference = element('div');
        reference.append(element('strong', 'Order #' + order.id.slice(-8)),
            element('p', displayRecordDate(order.placedAt), 'record-meta'));
        heading.append(reference, status);
        const lines = element('ul', null, 'profile-order-lines');
        lines.setAttribute('aria-label', 'Order items');
        for (const line of order.items) {
            const row = element('li');
            row.append(element('span', line.productName), element('span', '× ' + line.quantity));
            lines.append(row);
        }
        const total = element('div', null, 'profile-order-total');
        total.append(element('span', 'Total'), element('strong', money(order.total)));
        item.append(heading, lines, total);
        return item;
    }));
    byId('profile-order-status').textContent = resultCount(matches.length,
        profileOrders.length ? 'No matching orders.' : 'You have no orders yet.');
}

byId('profile-order-filter').addEventListener('input', renderProfileOrders);
profile.addEventListener('close', () => {
    profileRequest?.abort();
    profileOrders = [];
    byId('profile-orders').replaceChildren();
    byId('profile-order-filter').value = '';
});
byId('profile-button').addEventListener('click', async () => {
    if (account?.role !== 'CUSTOMER') return;
    const customer = account;
    const request = new AbortController();
    profileRequest = request;
    byId('profile-name').textContent = customer.fullName;
    byId('profile-email').textContent = customer.email;
    const list = byId('profile-orders');
    const status = byId('profile-order-status');
    list.replaceChildren();
    status.textContent = 'Loading orders…';
    profile.showModal();
    try {
        const response = await api('/api/orders', { auth: authorization, signal: request.signal });
        const orders = await response.json();
        if (account !== customer || request.signal.aborted) return;
        profileOrders = orders;
        renderProfileOrders();
    } catch (error) {
        if (account !== customer || request.signal.aborted) return;
        if (error.status === 401) profile.close();
        adminError(error, status, 'Sign in with your customer account to view your orders.');
    }
});

function staffError(error, status) {
    adminError(error, status, 'Sign in with an account that has permission for this action.');
}

function selectWorkspaceView(panel, name) {
    for (const control of panel.querySelectorAll('button[data-view]')) {
        control.setAttribute('aria-pressed', String(control.dataset.view === name));
    }
    for (const view of panel.querySelectorAll('[data-role-view]')) view.hidden = view.dataset.roleView !== name;
}

function openInventoryWorkspace(container, product) {
    container.append(inventoryWorkspace);
    byId('admin-scan-controls').hidden = account?.role !== 'ADMIN';
    loadStaffProducts(product ? 0 : staffProductPage, product);
    loadStaffScans();
    updateScanActions();
}

function openStaffView(name, product) {
    if (account?.role !== 'STAFF') return;
    selectWorkspaceView(staffPanel, name);
    if (name === 'scans') openInventoryWorkspace(byId('staff-scans-view'), product);
    else loadStaffOrders();
}

function openVendorView(name) {
    if (account?.role !== 'VENDOR') return;
    selectWorkspaceView(vendorPanel, name);
    if (name === 'orders') loadVendorOrders();
    else loadVendorProducts();
}

staffPanel.querySelector('.workspace-nav').addEventListener('click', (event) => {
    const button = event.target.closest('button[data-view]');
    if (button) openStaffView(button.dataset.view);
});
vendorPanel.querySelector('.workspace-nav').addEventListener('click', (event) => {
    const button = event.target.closest('button[data-view]');
    if (button) openVendorView(button.dataset.view);
});

async function loadStaffProducts(requestedPage = 0, chosenProduct) {
    if (!canUseInventory()) return;
    clearTimeout(staffProductSearchTimer);
    staffProductRequest?.abort();
    const request = new AbortController();
    staffProductRequest = request;
    const status = byId('staff-product-list-status');
    status.textContent = 'Loading products…';
    const params = new URLSearchParams({ page: requestedPage, size: 12, sort: 'name,asc' });
    if (staffProductFilter.value.trim()) params.set('q', staffProductFilter.value.trim());
    try {
        const response = await api('/api/products?' + params, { signal: request.signal });
        const result = await response.json();
        if (request.signal.aborted) return;
        const entries = result.content;
        if (chosenProduct && !entries.some((product) => product.id === chosenProduct.id)) entries.unshift(chosenProduct);
        const count = fillRecordList(staffProducts, entries,
            (product) => product.name + ' · ' + categories[product.category], { selectedId: chosenProduct?.id });
        updateScanActions();
        staffProductPage = result.page;
        byId('staff-product-pagination').hidden = result.totalPages < 2;
        byId('staff-product-previous').disabled = staffProductPage <= 0;
        byId('staff-product-next').disabled = staffProductPage >= result.totalPages - 1;
        status.textContent = count && result.totalPages > 1 ? 'Page ' + (staffProductPage + 1) + ' of ' + result.totalPages
            : resultCount(count, 'No matching products.');
    } catch (error) {
        if (!request.signal.aborted) {
            fillRecordList(staffProducts, [], () => '');
            updateScanActions();
            byId('staff-product-pagination').hidden = true;
            staffError(error, status);
        }
    }
}

staffProductFilter.addEventListener('input', () => {
    clearTimeout(staffProductSearchTimer);
    staffProductRequest?.abort();
    staffProducts.value = '';
    updateScanActions();
    staffProductSearchTimer = setTimeout(loadStaffProducts, 220);
});
staffProductFilter.addEventListener('keydown', (event) => {
    if (event.key !== 'Enter') return;
    event.preventDefault();
    loadStaffProducts();
});
byId('staff-product-previous').addEventListener('click', () => loadStaffProducts(staffProductPage - 1));
byId('staff-product-next').addEventListener('click', () => loadStaffProducts(staffProductPage + 1));

function selectedRecordId(list) {
    return list.querySelector('input:checked')?.value || '';
}

function displayRecordDate(timestamp) {
    if (!timestamp) return '';
    const date = new Date(timestamp);
    return Number.isNaN(date.getTime()) ? timestamp.replace('T', ' ').slice(0, 16) : recordDate.format(date);
}

function renderRecordChoices(list, entries, name, selectedId, describe, searchField) {
    const restoreFocus = list.contains(document.activeElement);
    const choices = entries.map((entry) => {
        const { title, badge, metadata, status } = describe(entry);
        const label = element('label', null, 'record-choice');
        const input = element('input');
        input.type = 'radio';
        input.name = name;
        input.value = entry.id;
        input.checked = entry.id === selectedId;
        const tag = element('span', badge, 'record-choice-badge');
        if (status) tag.dataset.status = status;
        label.append(input, element('strong', title, 'record-choice-title'), tag,
            element('span', metadata, 'record-choice-meta'));
        return label;
    });
    list.replaceChildren(...choices);
    if (restoreFocus) (list.querySelector('input:checked') || searchField).focus();
}

function staffOrderMetadata(order) {
    return [displayRecordDate(order.placedAt), '#' + order.id.slice(-8)].filter(Boolean).join(' · ');
}

function updateStaffOrderSelection() {
    const order = staffOrderRecords.find((entry) => entry.id === selectedRecordId(staffOrders));
    const transitions = orderTransitions[order?.status] || [];
    const actions = byId('staff-order-actions');
    actions.replaceChildren(...transitions.map((status) => {
        const control = element('button', staffActions[status], status === 'CANCELLED' ? 'danger-button' : 'primary staff-action');
        control.type = 'submit';
        control.value = status;
        control.disabled = staffOrderUpdating;
        return control;
    }));
    actions.hidden = !transitions.length;
    byId('staff-payment-hint').hidden = !transitions.includes('PAID');
    const selection = byId('staff-order-selection');
    if (order) selection.replaceChildren(element('strong', order.customerName || 'Customer name unavailable', 'record-choice-title'),
        document.createTextNode(statusLabel(order.status) + ' · ' + staffOrderMetadata(order)));
    else selection.textContent = 'Select an order to see its status and actions.';
}

function renderStaffOrders(selectedId = selectedRecordId(staffOrders)) {
    const search = byId('staff-order-filter');
    const matches = staffOrderRecords.filter((order) => matchesSearch(
        [order.customerName, order.id, order.status, order.placedAt, staffOrderMetadata(order)].join(' '), search.value));
    renderRecordChoices(staffOrders, matches, 'staff-order', selectedId, (order) => ({
        title: order.customerName || 'Customer name unavailable',
        badge: statusLabel(order.status),
        status: order.status,
        metadata: staffOrderMetadata(order)
    }), search);
    byId('staff-order-list-status').textContent = resultCount(matches.length, 'No matching orders available to update.');
    updateStaffOrderSelection();
}

async function loadStaffOrders(selectedId) {
    if (account?.role !== 'STAFF') return;
    staffOrderRequest?.abort();
    const request = new AbortController();
    staffOrderRequest = request;
    const status = byId('staff-order-list-status');
    status.textContent = 'Loading orders…';
    try {
        const response = await api('/api/orders/updatable', { auth: authorization, signal: request.signal });
        const orders = await response.json();
        if (request.signal.aborted) return;
        staffOrderRecords = orders;
        renderStaffOrders(selectedId);
    } catch (error) {
        if (!request.signal.aborted) staffError(error, status);
    }
}

byId('staff-order-filter').addEventListener('input', () => renderStaffOrders());
byId('staff-order-filter').addEventListener('keydown', (event) => {
    if (event.key === 'Enter') event.preventDefault();
});
byId('staff-refresh-orders').addEventListener('click', () => loadStaffOrders());
staffOrders.addEventListener('change', updateStaffOrderSelection);

function renderStaffScans(selectedId = selectedRecordId(staffScanList)) {
    const search = byId('staff-scan-filter');
    const matches = staffScanRecords.filter((scan) => matchesSearch(
        [scan.productName, scan.sequence, scan.scannedByName, scan.scannedBy, scan.timestamp,
            displayRecordDate(scan.timestamp), scan.productId].join(' '), search.value));
    renderRecordChoices(staffScanList, matches, 'staff-scan', selectedId, (scan) => ({
        title: scan.productName || 'Product unavailable',
        badge: scan.unitsAdded + (scan.unitsAdded === 1 ? ' unit' : ' units'),
        metadata: [scan.sequence, scan.scannedByName || scan.scannedBy, displayRecordDate(scan.timestamp)]
            .filter(Boolean).join(' · ')
    }), search);
    byId('staff-history-status').textContent = resultCount(matches.length, 'No matching scans.');
    loadStaffScanDetails();
}

async function loadStaffScans(selectedId) {
    if (!canUseInventory()) return;
    staffHistoryRequest?.abort();
    const request = new AbortController();
    staffHistoryRequest = request;
    const status = byId('staff-history-status');
    status.textContent = 'Loading scans…';
    try {
        const response = await api('/api/inventory/scans', { auth: authorization, signal: request.signal });
        const scans = await response.json();
        if (request.signal.aborted) return;
        staffScanRecords = scans.map((scan) => ({ ...scan, id: scan.scanId }));
        byId('admin-clear-scans').disabled = scans.length === 0 || adminScanBusy;
        renderStaffScans(selectedId);
    } catch (error) {
        if (!request.signal.aborted) staffError(error, status);
    }
}

async function loadStaffScanDetails() {
    if (!canUseInventory()) return;
    staffDetailsRequest?.abort();
    const details = byId('staff-scan-details');
    details.hidden = true;
    adminScanEdit.hidden = true;
    const scanId = selectedRecordId(staffScanList);
    if (!scanId) return;
    const request = new AbortController();
    staffDetailsRequest = request;
    const status = byId('staff-history-status');
    try {
        const response = await api('/api/inventory/scans/' + encodeURIComponent(scanId), {
            auth: authorization, signal: request.signal
        });
        const scan = await response.json();
        if (request.signal.aborted) return;
        details.replaceChildren(...[
            ['Product', scan.productName || scan.productId || 'Unavailable'],
            ['Sequence', scan.sequence],
            ['Boxes', scan.boxes.join(', ') || 'None'],
            ['Units added', scan.unitsAdded],
            ['Scanned by', scan.scannedByName || scan.scannedBy || 'Unavailable'],
            ['Recorded at', displayRecordDate(scan.timestamp)]
        ].map(([label, value]) => {
            const item = element('div');
            item.append(element('dt', label), element('dd', value));
            return item;
        }));
        details.hidden = false;
        if (account?.role === 'ADMIN' && scan.productId) {
            adminScanEdit.elements.sequence.value = scan.sequence;
            adminScanEdit.hidden = false;
        }
    } catch (error) {
        if (!request.signal.aborted) staffError(error, status);
    }
}

byId('staff-refresh-scans').addEventListener('click', () => loadStaffScans());
staffScanList.addEventListener('change', loadStaffScanDetails);
byId('staff-scan-filter').addEventListener('input', () => renderStaffScans());

function currentScanPreview() {
    return scanPreview && scanPreview.productId === staffProducts.value
        && scanPreview.sequence === staffScanForm.elements.sequence.value;
}

function updateScanActions() {
    if (!currentScanPreview()) scanPreview = null;
    const valid = Boolean(staffProducts.value && staffScanForm.elements.sequence.validity.valid);
    staffDecodeButton.disabled = staffScanBusy || !valid;
    staffScanForm.querySelector('[type="submit"]').disabled = staffScanBusy || !currentScanPreview();
    byId('staff-scan-preview').hidden = !currentScanPreview();
}

function invalidateScanPreview() {
    scanPreview = null;
    updateScanActions();
}

function scanInputChanged() {
    if (scanPreview) byId('staff-scan-status').textContent = '';
    invalidateScanPreview();
}

staffProducts.addEventListener('change', scanInputChanged);
staffScanForm.elements.sequence.addEventListener('input', scanInputChanged);

staffDecodeButton.addEventListener('click', async () => {
    if (!canUseInventory() || staffScanBusy || !staffProducts.value) return;
    const operator = account;
    const sequence = staffScanForm.elements.sequence;
    if (!sequence.reportValidity()) return;
    const preview = { productId: staffProducts.value, sequence: sequence.value };
    const status = byId('staff-scan-status');
    status.textContent = 'Previewing decoded boxes…';
    staffScanBusy = true;
    invalidateScanPreview();
    try {
        const response = await api('/api/scanner/decode?' + new URLSearchParams({ input: preview.sequence }));
        const boxes = await response.json();
        if (account !== operator) return;
        if (staffProducts.value !== preview.productId || sequence.value !== preview.sequence) {
            status.textContent = 'The scan changed. Preview the current sequence before recording.';
            return;
        }
        scanPreview = preview;
        byId('staff-preview-boxes').textContent = boxes.join(', ') || 'None';
        byId('staff-preview-units').textContent = boxes.reduce((sum, units) => sum + units, 0);
        status.textContent = 'Preview ready. Stock changes when you record the scan.';
    } catch (error) {
        if (account === operator) staffError(error, status);
    } finally {
        staffScanBusy = false;
        updateScanActions();
    }
});

staffScanForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!canUseInventory() || staffScanBusy || !currentScanPreview()) return;
    const operator = account;
    const status = byId('staff-scan-status');
    const { productId, sequence } = staffScanForm.elements;
    const id = productId.value.trim();
    if (!id) {
        status.textContent = 'Choose a product from the list.';
        productId.focus();
        return;
    }
    const recordedSequence = sequence.value;
    staffScanBusy = true;
    updateScanActions();
    status.textContent = 'Recording scan…';
    try {
        const response = await api('/api/inventory/scans', {
            method: 'POST', auth: authorization, body: { productId: id, sequence: recordedSequence }
        });
        const scan = await response.json();
        if (account === operator) {
            status.textContent = 'Recorded ' + scan.unitsAdded + ' units. Updated stock: ' + scan.stockNow + '.';
            if (sequence.value === recordedSequence) sequence.value = '';
            invalidateScanPreview();
            loadStaffScans(scan.scanId);
            loadCatalog(page);
        }
    } catch (error) {
        if (account === operator) staffError(error, status);
    } finally {
        staffScanBusy = false;
        updateScanActions();
    }
});

staffOrderForm.addEventListener('submit', (event) => {
    event.preventDefault();
    const target = event.submitter?.value;
    if (account?.role !== 'STAFF' || !target || staffOrderUpdating) return;
    const id = selectedRecordId(staffOrders);
    if (!id) return;
    if (target === 'CANCELLED') {
        pendingOrderCancellation = { id, staff: account };
        confirmOrderCancel.returnValue = 'keep';
        confirmOrderCancel.showModal();
    } else {
        updateStaffOrder(id, target);
    }
});

confirmOrderCancel.addEventListener('close', () => {
    const pending = pendingOrderCancellation;
    pendingOrderCancellation = null;
    if (pending?.staff === account && confirmOrderCancel.returnValue === 'cancel-order') {
        updateStaffOrder(pending.id, 'CANCELLED');
    }
});

async function updateStaffOrder(id, target) {
    if (account?.role !== 'STAFF' || staffOrderUpdating) return;
    const staff = account;
    const status = byId('staff-order-status');
    const selected = staffOrderRecords.find((entry) => entry.id === id);
    if (!selected || !orderTransitions[selected.status]?.includes(target)) {
        status.textContent = 'Choose an order and an available status.';
        (staffOrders.querySelector('input:checked') || byId('staff-order-filter')).focus();
        return;
    }
    staffOrderUpdating = true;
    status.textContent = 'Saving…';
    status.focus();
    updateStaffOrderSelection();
    try {
        const response = await api('/api/orders/' + id + '/status', {
            method: 'PATCH', auth: authorization, body: { status: target }
        });
        const order = await response.json();
        if (account === staff) {
            status.textContent = 'Order updated to ' + statusLabel(order.status) + '.';
            await loadStaffOrders(id);
        }
    } catch (error) {
        if (account === staff) staffError(error, status);
    } finally {
        staffOrderUpdating = false;
        if (account?.role === 'STAFF') updateStaffOrderSelection();
    }
}

async function changeScanHistory(method, scanId, body) {
    if (account?.role !== 'ADMIN' || adminScanBusy) return;
    const admin = account;
    const status = byId('admin-scan-status');
    const submit = adminScanEdit.querySelector('[type="submit"]');
    const clear = byId('admin-clear-scans');
    adminScanBusy = submit.disabled = clear.disabled = true;
    status.textContent = method === 'DELETE' ? 'Clearing scan history…' : 'Saving correction…';
    try {
        const path = '/api/inventory/scans' + (scanId ? '/' + encodeURIComponent(scanId) : '');
        await api(path, { method, auth: authorization, body });
        if (account !== admin) return;
        status.textContent = method === 'DELETE' ? 'Scan history cleared.' : 'Scan corrected and stock adjusted.';
        await loadStaffScans(scanId);
        if (method === 'PATCH') loadCatalog(page);
    } catch (error) {
        if (account === admin) adminError(error, status);
    } finally {
        adminScanBusy = submit.disabled = false;
        clear.disabled = staffScanRecords.length === 0;
    }
}

adminScanEdit.addEventListener('submit', (event) => {
    event.preventDefault();
    const scanId = selectedRecordId(staffScanList);
    if (scanId) changeScanHistory('PATCH', scanId, { sequence: adminScanEdit.elements.sequence.value });
});

byId('admin-clear-scans').addEventListener('click', () => {
    if (account?.role !== 'ADMIN') return;
    confirmScanClear.returnValue = 'keep';
    confirmScanClear.showModal();
});

confirmScanClear.addEventListener('close', () => {
    if (confirmScanClear.returnValue === 'clear') changeScanHistory('DELETE');
});

function vendorError(error, status) {
    const errors = Object.values(error.fieldErrors || {}).filter((value) => typeof value === 'string');
    if (error.status === 400 && errors.length) status.textContent = errors.join(' ');
    else adminError(error, status, 'This action requires an approved shop and a product owned by your account.');
}

function showVendorApproval() {
    const status = account?.vendorStatus;
    const messages = {
        APPROVED: 'Shop approved. You can add and manage your products.',
        PENDING: 'Shop approval is pending. An admin must approve it before you can change products.',
        BLOCKED: 'Your shop is blocked. Contact an admin to restore product management.'
    };
    byId('vendor-approval').textContent = messages[status] || 'Your account has no shop available for product management.';
    updateVendorProductControls();
}

function updateVendorProductControls() {
    const canWrite = account?.vendorStatus === 'APPROVED' && !writingProduct;
    vendorForm.querySelector('fieldset').disabled = !canWrite;
    vendorProducts.disabled = writingProduct;
    byId('vendor-delete-product').hidden = !vendorProducts.value || account?.vendorStatus !== 'APPROVED';
    byId('vendor-delete-product').disabled = !canWrite;
}

function showVendorCategoryFields() {
    for (const label of vendorForm.querySelectorAll('[data-vendor-category]')) {
        const active = label.dataset.vendorCategory === vendorForm.elements.category.value;
        const control = label.querySelector('input, select');
        label.hidden = !active;
        control.disabled = !active;
        control.required = active;
    }
}

function selectVendorProduct() {
    const product = vendorCatalog.find((entry) => entry.id === vendorProducts.value);
    vendorForm.reset();
    if (product) {
        for (const key of ['name', 'description', 'price', 'stock', 'category', 'size', 'warrantyMonths', 'material', 'minAge']) {
            vendorForm.elements[key].value = product[key] ?? '';
        }
    }
    byId('vendor-product-mode').textContent = product ? 'Edit product' : 'New product';
    byId('vendor-save-product').textContent = product ? 'Save changes' : 'Add product';
    showVendorCategoryFields();
    updateVendorProductControls();
}

function renderVendorProducts(selection) {
    const previous = vendorProducts.value;
    const count = fillRecordList(vendorProducts, vendorCatalog,
        (product) => product.name + ' · ' + product.stock + ' in stock', {
            query: byId('vendor-product-filter').value, selectedId: selection, newLabel: 'New product',
            searchText: (product) => product.name + ' ' + categories[product.category] + ' ' + (product.description || '')
        });
    if (selection !== undefined || previous !== vendorProducts.value) selectVendorProduct();
    byId('vendor-product-list-status').textContent = resultCount(count,
        vendorCatalog.length ? 'No matching products.' : 'Your shop has no products yet.');
}

async function loadVendorProducts(selection = vendorProducts.value) {
    if (account?.role !== 'VENDOR') return;
    const vendor = account;
    const request = Symbol();
    vendorCatalogRequest = request;
    const status = byId('vendor-product-list-status');
    status.textContent = 'Loading products…';
    try {
        const response = await api('/api/products/mine', { auth: authorization });
        const products = await response.json();
        if (account !== vendor || vendorCatalogRequest !== request) return;
        vendorCatalog = products;
        renderVendorProducts(selection);
    } catch (error) {
        if (account === vendor && vendorCatalogRequest === request) vendorError(error, status);
    }
}

async function refreshVendorProducts() {
    if (account?.role !== 'VENDOR' || writingProduct) return;
    const vendor = account;
    try {
        const response = await api('/api/me', { auth: authorization });
        const user = await response.json();
        if (account !== vendor) return;
        if (user.role !== 'VENDOR') {
            clearAccount();
            openSignIn('Your account role changed. Sign in again to continue.');
            return;
        }
        vendor.vendorStatus = user.vendorStatus;
        showVendorApproval();
        await loadVendorProducts();
    } catch (error) {
        if (account === vendor) vendorError(error, byId('vendor-product-list-status'));
    }
}

byId('vendor-refresh-products').addEventListener('click', refreshVendorProducts);
byId('vendor-product-filter').addEventListener('input', () => renderVendorProducts());
vendorProducts.addEventListener('change', () => {
    byId('vendor-product-status').textContent = '';
    selectVendorProduct();
});
vendorForm.elements.category.addEventListener('change', showVendorCategoryFields);

async function writeVendorProduct(id, method, body) {
    if (account?.role !== 'VENDOR' || account.vendorStatus !== 'APPROVED' || writingProduct) return;
    const vendor = account;
    vendorCatalogRequest = null;
    writingProduct = true;
    updateVendorProductControls();
    const status = byId('vendor-product-status');
    status.textContent = method === 'DELETE' ? 'Deleting product…' : 'Saving product…';
    try {
        const response = await api(id ? '/api/products/' + encodeURIComponent(id) : '/api/products',
            { method, auth: authorization, body });
        const result = method === 'DELETE' ? null : await response.json();
        if (account !== vendor) return;
        status.textContent = method === 'DELETE' ? 'Product deleted.' : result.name + ' saved.';
        await loadVendorProducts(result?.id || '');
        loadCatalog(page);
    } catch (error) {
        if (account === vendor) vendorError(error, status);
    } finally {
        writingProduct = false;
        updateVendorProductControls();
    }
}

vendorForm.addEventListener('submit', (event) => {
    event.preventDefault();
    const fields = vendorForm.elements;
    const name = fields.name.value.trim();
    const category = fields.category.value;
    if (!name || (category === 'FURNITURE' && !fields.material.value.trim())) {
        byId('vendor-product-status').textContent = !name ? 'Enter a product name.' : 'Enter the furniture material.';
        return;
    }
    const body = { name, description: fields.description.value.trim(), category,
        price: Number(fields.price.value), stock: Number(fields.stock.value) };
    if (category === 'CLOTHES') body.size = fields.size.value;
    if (category === 'ELECTRONICS') body.warrantyMonths = Number(fields.warrantyMonths.value);
    if (category === 'FURNITURE') body.material = fields.material.value.trim();
    if (category === 'TOYS') body.minAge = Number(fields.minAge.value);
    const id = vendorProducts.value;
    writeVendorProduct(id, id ? 'PUT' : 'POST', body);
});

byId('vendor-delete-product').addEventListener('click', () => {
    const product = vendorCatalog.find((entry) => entry.id === vendorProducts.value);
    if (!product || writingProduct || account?.vendorStatus !== 'APPROVED') return;
    productToDelete = { id: product.id, vendor: account };
    vendorDeleteDialog.returnValue = 'cancel';
    byId('confirm-product-delete-description').textContent = 'Delete ' + product.name + '? This will remove it from your catalog.';
    vendorDeleteDialog.showModal();
});
vendorDeleteDialog.addEventListener('close', () => {
    const deletion = productToDelete;
    productToDelete = null;
    if (deletion && deletion.vendor === account && vendorDeleteDialog.returnValue === 'delete') {
        writeVendorProduct(deletion.id, 'DELETE');
    }
});

function renderVendorOrders() {
    const previous = vendorOrders.value;
    const count = fillRecordList(vendorOrders, vendorOrderRecords, orderLabel, {
        query: byId('vendor-order-filter').value, searchText: orderSearchText
    });
    byId('vendor-order-status').textContent = resultCount(count, 'No matching orders for your shop.');
    if (previous && !vendorOrders.value) {
        vendorOrderRequest = null;
        byId('vendor-order-details').hidden = true;
    }
}

async function loadVendorOrders() {
    if (account?.role !== 'VENDOR') return;
    const vendor = account;
    const request = Symbol();
    vendorOrderRequest = request;
    const status = byId('vendor-order-status');
    status.textContent = 'Loading orders…';
    byId('vendor-order-details').hidden = true;
    try {
        const response = await api('/api/orders', { auth: authorization });
        const orders = await response.json();
        if (account !== vendor || vendorOrderRequest !== request) return;
        vendorOrderRecords = orders;
        vendorOrders.value = '';
        renderVendorOrders();
    } catch (error) {
        if (account === vendor && vendorOrderRequest === request) vendorError(error, status);
    }
}

byId('vendor-refresh-orders').addEventListener('click', loadVendorOrders);
byId('vendor-order-filter').addEventListener('input', renderVendorOrders);
vendorOrders.addEventListener('change', async () => {
    if (account?.role !== 'VENDOR') return;
    const vendor = account;
    const id = vendorOrders.value;
    const request = Symbol();
    vendorOrderRequest = request;
    byId('vendor-order-details').hidden = true;
    if (!id) return;
    const status = byId('vendor-order-status');
    status.textContent = 'Loading order…';
    try {
        const response = await api('/api/orders/' + encodeURIComponent(id), { auth: authorization });
        const order = await response.json();
        if (account !== vendor || vendorOrderRequest !== request) return;
        byId('vendor-order-summary').textContent = orderLabel(order);
        byId('vendor-order-items').replaceChildren(...order.items.map((item) =>
            element('li', item.quantity + ' × ' + item.productName + ' · ' + money(item.lineTotal))));
        byId('vendor-order-details').hidden = false;
        status.textContent = '';
    } catch (error) {
        if (account === vendor && vendorOrderRequest === request) vendorError(error, status);
    }
});

loadCatalog();
