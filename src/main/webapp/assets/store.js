const menus = document.querySelectorAll('.site-nav details');
for (const menu of menus) {
    menu.addEventListener('toggle', () => {
        if (menu.open) menu.querySelector('input[type=search]')?.focus();
    });
    menu.addEventListener('keydown', event => {
        if (event.key === 'Escape') {
            menu.open = false;
            menu.querySelector('summary').focus();
        }
    });
}
function closeOutside(event) {
    for (const menu of menus) {
        if (!menu.contains(event.target)) menu.open = false;
    }
}
document.addEventListener('click', closeOutside);
document.addEventListener('focusin', closeOutside);

const controls = document.querySelector('.slide-controls');
if (controls) {
    const slides = document.querySelectorAll('.spotlight');
    const dots = controls.querySelectorAll('[aria-pressed]');
    let current = 0;
    function show(index) {
        current = (index + slides.length) % slides.length;
        slides.forEach((slide, i) => {
            slide.hidden = i !== current;
            dots[i].setAttribute('aria-pressed', String(i === current));
        });
    }
    controls.firstElementChild.addEventListener('click', () => show(current - 1));
    controls.lastElementChild.addEventListener('click', () => show(current + 1));
    dots.forEach((dot, i) => dot.addEventListener('click', () => show(i)));
    controls.hidden = false;
}
