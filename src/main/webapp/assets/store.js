const controls = document.querySelector('.slide-controls');
if (controls) {
    const slides = document.querySelectorAll('.spotlight');
    const buttons = controls.querySelectorAll('button');
    buttons.forEach((button, index) => {
        button.addEventListener('click', () => {
            slides.forEach((slide, i) => {
                slide.hidden = i !== index;
                buttons[i].setAttribute('aria-pressed', String(i === index));
            });
        });
    });
    controls.hidden = false;
}
